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
    /** The weapons JARVIS locks at low charge, and what they need, as in the power JSON. */
    private static final List<Weapon> WEAPONS = List.of(new Weapon(SuitModule.REPULSOR, 2_000, 5),
        new Weapon(SuitModule.UNIBEAM, 10_000, 5), new Weapon(SuitModule.LASER, 300, 5));
    /** A Mark I weapon that knows nothing of JARVIS: it burns as long as there is power for it. */
    private static final Weapon FLAMETHROWER = new Weapon(SuitModule.FLAMETHROWER, 150, 0);

    private record Weapon(HasModuleCondition module, HasSuitPowerCondition power) {
        Weapon(SuitModule module, int amount, int percent) {
            this(new HasModuleCondition(module), new HasSuitPowerCondition(amount, percent));
        }

        boolean isIn(SuitModules installed) {
            return installed.has(module.module());
        }

        boolean works(DataContext context) {
            return module.test(context) && power.test(context);
        }
    }

    public enum State {
        /** The suit does not have it. */
        ABSENT,
        LOCKED,
        /** Only the simplest is left: the glide on the emergency reserve, or the flamethrower. */
        BACKUP,
        READY,
        /** Only flight: the precision hover is on. */
        HOVER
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
        if (SuitPowerTicker.onBackupPower(entity)) {
            return State.BACKUP;
        }
        return PrecisionHoverAbility.isOn(entity) ? State.HOVER : State.READY;
    }

    private static State weapons(LivingEntity entity, boolean suitedUp) {
        SuitModules installed = entity.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_MODULES.get());
        boolean hasLocked = installed != null && WEAPONS.stream().anyMatch(weapon -> weapon.isIn(installed));
        if (!hasLocked && (installed == null || !FLAMETHROWER.isIn(installed))) {
            return State.ABSENT;
        }
        if (!suitedUp) {
            return State.LOCKED;
        }
        DataContext context = DataContext.forEntity(entity);
        if (WEAPONS.stream().anyMatch(weapon -> weapon.works(context))) {
            return State.READY;
        }
        if (!FLAMETHROWER.works(context)) {
            return State.LOCKED;
        }
        return hasLocked ? State.BACKUP : State.READY;
    }

    /** Whether everything the suit has works, with power to spare. */
    public boolean allReady() {
        return percent > YELLOW_PERCENT && flight != State.LOCKED && flight != State.BACKUP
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
