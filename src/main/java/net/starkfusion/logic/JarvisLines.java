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

    private final Deque<T> urgent = new ArrayDeque<>();
    private final Deque<T> ordinary = new ArrayDeque<>();
    private @Nullable T current;
    private boolean currentUrgent;
    private long shownAt;

    public void add(T line, boolean isUrgent) {
        Deque<T> queue = isUrgent ? urgent : ordinary;
        if (queue.size() < MAX_QUEUED) {
            queue.add(line);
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
        if (current != null && !currentUrgent && !urgent.isEmpty()) {
            ordinary.addFirst(current);
            current = null;
        }
        if (current != null) {
            return null;
        }
        currentUrgent = !urgent.isEmpty();
        current = currentUrgent ? urgent.poll() : holdOrdinary ? null : ordinary.poll();
        shownAt = nowMillis;
        return current;
    }

    /** The line to show now, or {@code null}. */
    public @Nullable T current() {
        return current;
    }

    /** Takes a line back, on screen or not. */
    public void remove(T line) {
        urgent.remove(line);
        ordinary.remove(line);
        if (line.equals(current)) {
            current = null;
        }
    }

    public void clear() {
        urgent.clear();
        ordinary.clear();
        current = null;
    }
}
