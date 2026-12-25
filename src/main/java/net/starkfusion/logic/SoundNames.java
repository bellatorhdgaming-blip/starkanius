package net.starkfusion.logic;

import java.util.List;

/**
 * The names of all sounds of the mod: the file path with dots, so {@code weapon.repulsor} is
 * {@code sounds/weapon/repulsor.ogg}. Kept apart from the registry so the JUnit tests can compare it with the files.
 */
public final class SoundNames {
    public static final List<String> ALL = List.of(
        // Played from Java.
        "jarvis.notice", "jarvis.warning", "jarvis.critical", "suit.attach", "machine.fabricator_loop", "machine.done",
        "reactor.start", "reactor.loop", "reactor.stop",
        // Played from the suit powers, the suit flight type and the suit sets (JSON).
        "weapon.repulsor", "weapon.unibeam", "weapon.missile", "weapon.laser_loop", "weapon.flamethrower_loop",
        "flight.start", "flight.loop", "suit.helmet_open", "suit.helmet_close",
        // For things that are not built yet.
        "weapon.unibeam_charge", "flight.land", "suit.case_unfold", "suit.part_arrive", "machine.accelerator_loop",
        "reactor.overload", "reactor.unstable_loop", "nano.form", "nano.weapon", "hulkbuster.step", "veronica.land",
        "vision.density", "vision.transfer");

    private SoundNames() {
    }
}
