package net.starkfusion.power;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.starkfusion.SFConfig;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.ImplantData;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.logic.FlightLimiter;
import net.starkfusion.logic.PowerDrainModel;
import net.starkfusion.logic.ReactorTier;
import net.threetag.palladium.entity.flight.EntityFlightHandler;

/**
 * Server-side suit power, once per player tick: burns the reactor core, charges the chest battery, drains it for
 * life support and flight, runs the T1 flight limiter and altitude icing, and grounds Palladium flight that the battery
 * can no longer pay for or that ice has stopped. Every {@link JarvisAlerts#INTERVAL} ticks it also lets JARVIS speak.
 * The battery lives on the chest item, so it travels with the suit; per-tick changes reach the item through
 * {@link SuitPowerBuffer}, about once a second. The reactor comes from {@link ReactorResolver}.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitPowerTicker {
    private static final int PENALTY_REFRESH = 20;
    private static final int PENALTY_DURATION = 60;
    private static final int HARDCORE_DAMAGE_INTERVAL = 40;

    private SuitPowerTicker() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level() instanceof ServerLevel level) {
            implantPenalty(player, level, player.tickCount);
            tick(player);
            if (player.tickCount % JarvisAlerts.INTERVAL == 0) {
                JarvisAlerts.update(player);
            }
        }
    }

    /**
     * The cost of a dead implant: slowness II and weakness II while the implanted reactor is empty (a depleted T2 core),
     * refreshed every second, and with {@link SFConfig#hardcoreImplant()} also 1 damage every 40 ticks. A mounted
     * reactor never triggers it, and neither does having no implant at all.
     */
    public static void implantPenalty(Player player, ServerLevel level, int age) {
        if (age % PENALTY_REFRESH != 0) {
            return;
        }
        ResolvedReactor reactor = ReactorResolver.resolve(player);
        if (reactor.source() != ReactorSource.IMPLANT || !reactor.data().isDepleted()) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, PENALTY_DURATION, 1, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PENALTY_DURATION, 1, true, false, true));
        if (SFConfig.hardcoreImplant() && age % HARDCORE_DAMAGE_INTERVAL == 0) {
            player.hurtServer(level, level.damageSources().generic(), 1.0F);
        }
    }

    public static void tick(Player player) {
        SuitPowerBuffer.reconcile(player);
        ResolvedReactor reactor = ReactorResolver.resolve(player);
        ArcReactorData core = reactor.data();
        ArcReactorData mountedAfter = burnCore(player, reactor);

        SuitBattery battery = chestBattery(player);
        if (battery == null) {
            if (mountedAfter != null) {
                SuitPowerBuffer.record(player, null, mountedAfter);
            }
            setLastDrain(player, 0L);
            IcingTracker.tick(player, false);
            // Taking the suit off must not skip a T1 cooldown, so it keeps running down.
            setLimiter(player, player.getData(SFAttachments.FLIGHT_LIMITER.get()).grounded());
            return;
        }

        ReactorTier tier = core.tier();
        long capacity = ReactorResolver.capacity(tier);
        long charge = core.isDepleted() ? 0L : tier.chargePerTick();
        SuitBattery charged = charge(battery, charge, capacity);

        EntityFlightHandler flight = EntityFlightHandler.get(player);
        boolean flying = flight != null && flight.isFlying();
        boolean onBackup = charged.stored() == 0L;
        SuitBattery drained = drain(charged, flying, player.getKnownMovement().y > 0.0,
            flying && PrecisionHoverAbility.isOn(player), player.getArmorValue());
        setLastDrain(player, total(charged) - total(drained));
        SuitPowerBuffer.record(player, drained, mountedAfter);

        FlightLimiter limiter = player.getData(SFAttachments.FLIGHT_LIMITER.get()).next(flying && !onBackup, tier);
        setLimiter(player, limiter);
        IcingTracker.tick(player, flying);
        if (flying && (!mayFly(drained, limiter.cooldownLeft() > 0, tier, capacity) || IcingTracker.blocksFlight(player))) {
            flight.forceStopFlight();
        }
    }

    /**
     * Burns one tick of palladium in the effective reactor. The implant always burns (it sits in the body); a mounted
     * reactor only while its suit is worn. The implant stack lives in the never-equipped implant attachment, so it is
     * updated in place without any packet and only re-synced when it runs dry. A mounted core is returned instead of
     * written, so {@link SuitPowerBuffer} can buffer it with the battery; {@code null} means no mounted core changed.
     */
    private static ArcReactorData burnCore(Player player, ResolvedReactor reactor) {
        ArcReactorData before = reactor.data();
        ArcReactorData after = before.tick();
        if (after == before) {
            return null;
        }
        if (reactor.source() == ReactorSource.IMPLANT) {
            ItemStack implant = player.getData(SFAttachments.IMPLANT.get()).reactor();
            implant.set(SFDataComponents.ARC_REACTOR.get(), after);
            if (after.isDepleted() != before.isDepleted()) {
                player.setData(SFAttachments.IMPLANT.get(), new ImplantData(implant));
            }
            return null;
        }
        return reactor.source() == ReactorSource.SUIT ? after : null;
    }

    /**
     * Adds reactor charge after fitting the battery to the reactor's capacity with {@link SuitBattery#rebalance}. No
     * energy is ever lost when the suit moves to a smaller reactor: a battery above its capacity is kept and just not
     * charged. Without a reactor (capacity 0) the battery is left untouched.
     */
    public static SuitBattery charge(SuitBattery battery, long amount, long capacity) {
        if (capacity <= 0L) {
            return battery;
        }
        SuitBattery fitted = battery.rebalance(capacity);
        return amount > 0L ? fitted.charge(amount, capacity) : fitted;
    }

    /**
     * One tick of drain. Powered flight is paid from stored energy only; on backup power (stored == 0) the flight is a
     * cheap glide paid from the reserve. Base drain may always use the reserve, since it keeps the HUD alive.
     */
    public static SuitBattery drain(SuitBattery battery, boolean flying, boolean ascending, int armorPoints) {
        return drain(battery, flying, ascending, false, armorPoints);
    }

    /** Like {@link #drain(SuitBattery, boolean, boolean, int)}; on the precision hover its own price replaces that of flight. */
    public static SuitBattery drain(SuitBattery battery, boolean flying, boolean ascending, boolean hovering, int armorPoints) {
        boolean onBackup = battery.stored() == 0L;
        long flightDrain = !flying ? 0L
            : onBackup ? PowerDrainModel.glideDrainPerTick()
            : hovering ? PowerDrainModel.hoverDrainPerTick()
            : PowerDrainModel.flightDrainPerTick(ascending);
        return battery
            .drain(flightDrain, onBackup)
            .drain(PowerDrainModel.baseDrainPerTick(armorPoints), true);
    }

    /**
     * The chest item's suit battery, or {@code null} when the entity wears no powered suit. On the server this includes
     * the changes {@link SuitPowerBuffer} has not yet written into the item.
     */
    public static SuitBattery chestBattery(LivingEntity entity) {
        return SuitPowerBuffer.battery(entity);
    }

    /**
     * Whether the suit may fly: powered flight needs a reactor, stored energy and a T1 reactor out of cooldown; with
     * only the reserve left it may still glide (see {@link #onBackupPower}). A suit without a reactor never has powered
     * flight. An iced Mark II may not fly at all.
     */
    public static boolean canFly(LivingEntity entity) {
        SuitBattery battery = chestBattery(entity);
        if (battery == null || IcingTracker.blocksFlight(entity)) {
            return false;
        }
        ReactorTier tier = ReactorResolver.resolve(entity).data().tier();
        return mayFly(battery, entity.getData(SFAttachments.FLIGHT_COOLDOWN.get()), tier, ReactorResolver.capacity(tier));
    }

    /** Stored energy is gone but the emergency reserve is not: only glide flight and the HUD remain. */
    public static boolean onBackupPower(LivingEntity entity) {
        SuitBattery battery = chestBattery(entity);
        return battery != null && battery.stored() == 0L && battery.reserve() > 0L;
    }

    private static boolean mayFly(SuitBattery battery, boolean coolingDown, ReactorTier tier, long capacity) {
        if (battery.stored() > 0L) {
            // No reactor, no powered flight, whatever charge the suit still holds.
            return capacity > 0L && (tier.maxContinuousFlightTicks() <= 0 || !coolingDown);
        }
        // Intentional: the reserve glide ignores the T1 cooldown, because landing safely matters more than the limit.
        return battery.reserve() > 0L;
    }

    private static long total(SuitBattery battery) {
        return battery.stored() + battery.reserve();
    }

    private static void setLastDrain(Player player, long drain) {
        if (player.getData(SFAttachments.LAST_SUIT_DRAIN.get()) != drain) {
            player.setData(SFAttachments.LAST_SUIT_DRAIN.get(), drain);
        }
    }

    /** Stores the flight limiter, and re-syncs the cooldown flag only when it flips. */
    public static void setLimiter(Player player, FlightLimiter limiter) {
        if (!player.getData(SFAttachments.FLIGHT_LIMITER.get()).equals(limiter)) {
            player.setData(SFAttachments.FLIGHT_LIMITER.get(), limiter);
        }
        boolean coolingDown = limiter.cooldownLeft() > 0;
        if (player.getData(SFAttachments.FLIGHT_COOLDOWN.get()) != coolingDown) {
            player.setData(SFAttachments.FLIGHT_COOLDOWN.get(), coolingDown);
        }
    }
}
