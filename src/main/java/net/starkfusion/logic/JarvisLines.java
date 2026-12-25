package net.starkfusion.logic;

import java.util.ArrayDeque;
import java.util.Deque;
import org.jspecify.annotations.Nullable;

/**
 * The lines JARVIS has yet to say, shown one after another. Urgent lines go first and take the place of an ordinary one
 * on screen, which then comes back after them.
 */
public final class JarvisLines<T> {
    /** How long each line shows. */
    public static final long DISPLAY_MILLIS = 3000L;
    /** The most lines of each kind that wait; more are dropped. */
    public static final int MAX_QUEUED = 8;

    /** @param power says something about the charge */
    private record Entry<T>(T line, boolean power) {
    }

    private final Deque<Entry<T>> urgent = new ArrayDeque<>();
    private final Deque<Entry<T>> ordinary = new ArrayDeque<>();
    private @Nullable Entry<T> current;
    private boolean currentUrgent;
    private long shownAt;

    public void add(T line, boolean isUrgent) {
        add(new Entry<>(line, false), isUrgent);
    }

    /**
     * A line about the charge. It makes those that still wait old news, so a drop past several thresholds gives one line,
     * the last one added.
     */
    public void addPower(T line, boolean isUrgent) {
        urgent.removeIf(Entry::power);
        ordinary.removeIf(Entry::power);
        add(new Entry<>(line, true), isUrgent);
    }

    /** An ordinary line that belongs to this moment: it goes before all others but the urgent ones. */
    public void addNext(T line) {
        pushAside();
        ordinary.addFirst(new Entry<>(line, false));
    }

    private void add(Entry<T> entry, boolean isUrgent) {
        Deque<Entry<T>> queue = isUrgent ? urgent : ordinary;
        if (queue.size() < MAX_QUEUED) {
            queue.add(entry);
        }
    }

    /** Puts an ordinary line on screen back in front of the queue. An old charge does not come back. */
    private void pushAside() {
        if (current != null && !currentUrgent) {
            if (!current.power() || urgent.stream().noneMatch(Entry::power)) {
                ordinary.addFirst(current);
            }
            current = null;
        }
    }

    /**
     * Moves on when the current line has had its time. Returns the line that appeared now, or {@code null}.
     *
     * @param holdOrdinary only urgent lines may appear
     */
    public @Nullable T tick(long nowMillis, boolean holdOrdinary) {
        if (current != null && nowMillis - shownAt >= DISPLAY_MILLIS) {
            current = null;
        }
        if (!urgent.isEmpty()) {
            pushAside();
        }
        if (current != null) {
            return null;
        }
        currentUrgent = !urgent.isEmpty();
        current = currentUrgent ? urgent.poll() : holdOrdinary ? null : ordinary.poll();
        shownAt = nowMillis;
        return current();
    }

    /** The line to show now, or {@code null}. */
    public @Nullable T current() {
        return current == null ? null : current.line();
    }

    /** Takes a line back, on screen or not. */
    public void remove(T line) {
        urgent.removeIf(entry -> entry.line().equals(line));
        ordinary.removeIf(entry -> entry.line().equals(line));
        if (current != null && current.line().equals(line)) {
            current = null;
        }
    }

    public void clear() {
        urgent.clear();
        ordinary.clear();
        current = null;
    }
}
