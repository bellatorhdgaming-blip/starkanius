package net.starkfusion.effect;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.starkfusion.SFConfig;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.ToxicityData;
import net.starkfusion.logic.ToxicityModel;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.ReactorSource;
import net.starkfusion.power.ResolvedReactor;

/**
 * Server-side palladium poisoning: accumulates toxicity for implanted palladium reactors and applies the stage effects.
 * Work happens once per second; stage 3 (dark veins) is purely a client overlay and has no extra server effect.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ToxicityEffects {
    public static final ResourceKey<DamageType> PALLADIUM_POISONING =
        ResourceKey.create(Registries.DAMAGE_TYPE, StarkFusion.id("palladium_poisoning"));
    public static final Identifier HEALTH_MODIFIER_ID = StarkFusion.id("toxicity_health");

    /** Ticks between effect applications and toxicity updates. */
    public static final int INTERVAL = 20;
    /** Ticks between stage 4 damage pulses. */
    public static final int DAMAGE_INTERVAL = 200;
    private static final double MAX_HEALTH_PENALTY = -4.0;
    private static final int WEAKNESS_DURATION = INTERVAL * 3;

    private ToxicityEffects() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level() instanceof ServerLevel serverLevel) {
            process(player, serverLevel, player.tickCount);
        }
    }

    /** One tick at the given player age. Acts only on every {@link #INTERVAL}th tick, batching that many ticks of gain. */
    public static void process(Player player, ServerLevel level, int age) {
        if (age % INTERVAL != 0) {
            return;
        }
        ToxicityData data = player.getData(SFAttachments.TOXICITY.get());
        boolean burning = isBurningImplant(ReactorResolver.resolve(player));
        long drain = player.getData(SFAttachments.LAST_SUIT_DRAIN.get());
        double gain = ToxicityModel.gainPerTick(burning, drain, data.chlorophyllActive()) * INTERVAL
            * SFConfig.toxicityGainMultiplier();
        ToxicityData next = new ToxicityData(data.value() + gain, data.chlorophyllTicks() - INTERVAL);
        if (!next.equals(data)) {
            player.setData(SFAttachments.TOXICITY.get(), next);
        }
        applyStageEffects(player, level, next.stage(), age % DAMAGE_INTERVAL == 0);
    }

    /** Applies the server effects of a stage. Stage 3 adds nothing here; the HUD draws it. */
    public static void applyStageEffects(Player player, ServerLevel level, int stage, boolean damagePulse) {
        if (stage >= 1) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_DURATION, 0, true, false, true));
        }
        setHealthPenalty(player, stage >= 2);
        if (stage >= 4 && damagePulse) {
            DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(PALLADIUM_POISONING));
            player.hurtServer(level, source, 1.0F);
        }
    }

    private static void setHealthPenalty(Player player, boolean active) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        if (active) {
            if (!maxHealth.hasModifier(HEALTH_MODIFIER_ID)) {
                maxHealth.addTransientModifier(new AttributeModifier(HEALTH_MODIFIER_ID, MAX_HEALTH_PENALTY,
                    AttributeModifier.Operation.ADD_VALUE));
            }
        } else {
            maxHealth.removeModifier(HEALTH_MODIFIER_ID);
        }
    }

    /** True when the player has an implanted palladium reactor (a depleted T2 core still counts). */
    public static boolean hasImplantedPalladium(Player player) {
        ResolvedReactor reactor = ReactorResolver.resolve(player);
        return reactor.source() == ReactorSource.IMPLANT && reactor.data().tier().usesPalladium();
    }

    private static boolean isBurningImplant(ResolvedReactor reactor) {
        return reactor.source() == ReactorSource.IMPLANT && reactor.data().tier().usesPalladium()
            && !reactor.data().isDepleted();
    }

    /** Lowers toxicity and adds chlorophyll protection. */
    public static void applyRemedy(Player player, double amount, int chlorophyllTicks) {
        ToxicityData data = player.getData(SFAttachments.TOXICITY.get());
        double lowered = ToxicityModel.applyRemedy(data.value(), amount, hasImplantedPalladium(player));
        player.setData(SFAttachments.TOXICITY.get(),
            new ToxicityData(lowered, data.chlorophyllTicks() + chlorophyllTicks));
    }
}
