package net.starkfusion.power;

import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.logic.HelmetOpenProgress;
import net.starkfusion.logic.SuitModule;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.item.Openable;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.FlightAbility;

/**
 * What the suit HUD shows about a worn suit. Reads only what both sides know, so the client can use it and GameTests
 * can check it.
 *
 * @param percent charge of the battery, reserve included, or {@link #NO_REACTOR}
 */
public record SuitHudStatus(int percent, State flight, State weapons) {
    public static final int NO_REACTOR = -1;
    /** Charge at and below which the HUD turns yellow, and JARVIS no longer calls everything ready. */
    public static final int YELLOW_PERCENT = 40;
    /** The stored charge every weapon needs, as in the power JSON. */
    private static final HasSuitPowerCondition WEAPON_POWER = new HasSuitPowerCondition(0, 5);
    private static final List<HasModuleCondition> WEAPONS = List.of(
        new HasModuleCondition(SuitModule.REPULSOR), new HasModuleCondition(SuitModule.UNIBEAM),
        new HasModuleCondition(SuitModule.LASER), new HasModuleCondition(SuitModule.FLAMETHROWER));

    public enum State {
        /** The suit does not have it. */
        ABSENT,
        LOCKED,
        /** Flight on the emergency reserve: only the glide. */
        BACKUP,
        READY
    }

    public static SuitHudStatus of(LivingEntity entity) {
        SuitBattery battery = SuitPowerTicker.chestBattery(entity);
        long capacity = ReactorResolver.capacity(ReactorResolver.resolve(entity).data().tier());
        int percent = battery == null || capacity <= 0L ? NO_REACTOR : battery.percent(capacity);
        boolean suitedUp = SuitUp.isSuitedUp(entity);
        return new SuitHudStatus(percent, flight(entity, suitedUp), weapons(entity, suitedUp));
    }

    private static State flight(LivingEntity entity, boolean suitedUp) {
        EntityPowerHandler powers = PowerUtil.getPowerHandler(entity);
        boolean flies = powers != null && powers.getPowers().stream()
            .flatMap(power -> power.getAbilities().values().stream())
            .anyMatch(ability -> ability.getAbility() instanceof FlightAbility);
        if (!flies) {
            return State.ABSENT;
        }
        if (!suitedUp || !SuitPowerTicker.canFly(entity)) {
            return State.LOCKED;
        }
        return SuitPowerTicker.onBackupPower(entity) ? State.BACKUP : State.READY;
    }

    private static State weapons(LivingEntity entity, boolean suitedUp) {
        SuitModules installed = entity.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_MODULES.get());
        if (installed == null || WEAPONS.stream().noneMatch(weapon -> installed.has(weapon.module()))) {
            return State.ABSENT;
        }
        DataContext context = DataContext.forEntity(entity);
        boolean ready = suitedUp && WEAPON_POWER.test(context) && WEAPONS.stream().anyMatch(weapon -> weapon.test(context));
        return ready ? State.READY : State.LOCKED;
    }

    /** Whether everything the suit has works, with power to spare. */
    public boolean allReady() {
        return percent > YELLOW_PERCENT && (flight == State.READY || flight == State.ABSENT)
            && (weapons == State.READY || weapons == State.ABSENT);
    }

    /** Whether a helmet with a mask is worn. */
    public static boolean hasMask(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).has(PalladiumDataComponents.Items.OPENABLE.get());
    }

    /** Whether the mask of the worn helmet is all the way down. */
    public static boolean isMaskClosed(LivingEntity entity) {
        ItemStack helmet = entity.getItemBySlot(EquipmentSlot.HEAD);
        Openable openable = helmet.get(PalladiumDataComponents.Items.OPENABLE.get());
        return openable != null && !openable.isOpened(helmet) && HelmetOpenProgress.of(
            openable.getOpenTimer(helmet, entity.level()), SuitMoLangQueries.duration(openable), false) == 0.0F;
    }
}
