package net.starkfusion.logic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Decides which JARVIS power alerts a suit's charge level triggers. Each alert fires when the charge drops below its
 * threshold and then stays quiet until the charge has climbed back to at least threshold + {@link #REARM_MARGIN}, so a
 * charge wobbling around a threshold speaks once. Pure Java so it can be unit tested without Minecraft.
 *
 * <p>{@code fired} holds the thresholds that have fired and are not yet re-armed. The countdown has three thresholds
 * under one alert, so the state is keyed by threshold, not by alert. Backup power uses {@link #BACKUP_THRESHOLD}: it is
 * driven by the backup flag rather than the percent, because the percent includes the reserve and never reads 0 while
 * backup power remains. {@code lastPercent} is {@link #UNKNOWN} before the first reading.
 */
public record JarvisAlertTracker(Set<Integer> fired, int lastPercent) {
    public static final int UNKNOWN = -1;
    public static final int REARM_MARGIN = 5;
    public static final int BACKUP_THRESHOLD = 0;
    public static final JarvisAlertTracker INITIAL = new JarvisAlertTracker(Set.of(), UNKNOWN);

    /** Percent thresholds, highest first, so a big drop reports them in the order they were crossed. */
    private static final List<Threshold> THRESHOLDS = List.of(
        new Threshold(40, JarvisAlert.POWER_40),
        new Threshold(20, JarvisAlert.POWER_20),
        new Threshold(15, JarvisAlert.POWER_15),
        new Threshold(13, JarvisAlert.COUNTDOWN),
        new Threshold(11, JarvisAlert.COUNTDOWN),
        new Threshold(7, JarvisAlert.COUNTDOWN),
        new Threshold(5, JarvisAlert.POWER_CRITICAL_5));

    private record Threshold(int percent, JarvisAlert alert) {
        /** The countdown speaks its step; the other alerts carry the current charge. */
        JarvisEvent event(int current) {
            return new JarvisEvent(alert, alert == JarvisAlert.COUNTDOWN ? percent : current);
        }
    }

    public record Result(JarvisAlertTracker next, List<JarvisEvent> events) {
    }

    public JarvisAlertTracker {
        fired = Set.copyOf(fired);
    }

    /** A reading without backup power. */
    public Result update(int percent) {
        return update(percent, false);
    }

    /**
     * One reading of the charge. The first reading only records which thresholds are already passed, so putting on a
     * half-empty suit does not replay every alert above its level.
     */
    public Result update(int percent, boolean onBackup) {
        Set<Integer> nextFired = new HashSet<>(fired);
        List<JarvisEvent> events = new ArrayList<>();
        boolean first = lastPercent == UNKNOWN;
        for (Threshold threshold : THRESHOLDS) {
            step(nextFired, events, threshold.percent(), percent < threshold.percent(), percent, first,
                () -> threshold.event(percent));
        }
        step(nextFired, events, BACKUP_THRESHOLD, onBackup, percent, first,
            () -> new JarvisEvent(JarvisAlert.BACKUP_POWER, percent));
        return new Result(new JarvisAlertTracker(nextFired, percent), List.copyOf(events));
    }

    private static void step(Set<Integer> fired, List<JarvisEvent> events, int threshold, boolean below, int percent,
                             boolean first, Supplier<JarvisEvent> event) {
        if (percent >= threshold + REARM_MARGIN) {
            fired.remove(threshold);
        }
        if (below && fired.add(threshold) && !first) {
            events.add(event.get());
        }
    }
}
