package net.starkfusion.power;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.starkfusion.SFConfig;
import net.starkfusion.StarkFusion;
import net.starkfusion.logic.HelmetOpenProgress;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.event.RegisterMoLangQueriesEvent;
import net.threetag.palladium.item.Openable;
import net.threetag.palladium.logic.molang.EntityContext;
import org.jspecify.annotations.Nullable;
import team.unnamed.mocha.runtime.binding.Binding;
import team.unnamed.mocha.runtime.value.ObjectProperty;
import team.unnamed.mocha.runtime.value.ObjectValue;

/**
 * MoLang queries in the {@code stark_fusion} namespace, used by the {@code overrides} of the suit render layers
 * and the animation of the superhero landing.
 * Palladium fires the event on both sides during common setup and nothing here is client-only, so the queries are
 * registered on both; that also lets GameTests evaluate them.
 */
@Binding(StarkFusion.MOD_ID)
public final class SuitMoLangQueries implements ObjectValue {
    private static final Map<Openable, Integer> DURATIONS = new ConcurrentHashMap<>();

    private final EntityContext context;

    private SuitMoLangQueries(EntityContext context) {
        this.context = context;
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterMoLangQueriesEvent event) {
            event.register(StarkFusion.MOD_ID, SuitMoLangQueries.class, SuitMoLangQueries::new);
        }
    }

    /** {@code stark_fusion.helmet_open()}: how open the worn helmet is, 0 to 1. 0 when nothing openable is worn. */
    @Binding("helmet_open")
    public double helmetOpen() {
        Entity entity = context.entity();
        if (!(entity instanceof LivingEntity living)) {
            return 0.0;
        }
        ItemStack helmet = living.getItemBySlot(EquipmentSlot.HEAD);
        Openable openable = helmet.get(PalladiumDataComponents.Items.OPENABLE.get());
        if (openable == null) {
            return 0.0;
        }
        // Off the client Palladium reports a partial tick of 1, which would put the mask a tick ahead of the timer.
        float partialTick = living.level().isClientSide() ? context.partialTick() : 0.0F;
        return HelmetOpenProgress.of(openable.getOpenTimer(helmet, living.level()), duration(openable),
            openable.isOpened(helmet), partialTick);
    }

    /**
     * {@code stark_fusion.suit_up(start, end)}: how far a plate that moves in that part of the suit-up has come, 0 to 1.
     * The part is given as shares of the whole time. 1 when no suit-up is going on, so a suit at rest stands still.
     */
    @Binding("suit_up")
    public double suitUp(double start, double end) {
        if (!(context.entity() instanceof LivingEntity living)) {
            return 1.0;
        }
        boolean client = living.level().isClientSide();
        return SuitUp.progress(living, (float) start, (float) end, client ? context.partialTick() : 0.0F,
            client && SFConfig.shortSuitUp());
    }

    /** {@code stark_fusion.landing_pose()}: 1 while the pose of a superhero landing is drawn, else 0. */
    @Binding("landing_pose")
    public double landingPose() {
        return context.entity() instanceof LivingEntity living && SuitLanding.isPosing(living) ? 1.0 : 0.0;
    }

    /**
     * Ticks the item takes to open. Palladium has no getter for it, but an opened stack that never started a
     * transition reports the full duration as its timer (1 for items that open at once).
     */
    public static int duration(Openable openable) {
        return DURATIONS.computeIfAbsent(openable, o -> {
            ItemStack opened = new ItemStack(Items.STICK);
            opened.set(PalladiumDataComponents.Items.OPENED.get(), true);
            return o.getOpenTimer(opened, null);
        });
    }

    /** Queries are found through their {@link Binding}, as in Palladium's own query classes. */
    @Override
    public @Nullable ObjectProperty getProperty(String name) {
        return null;
    }
}
