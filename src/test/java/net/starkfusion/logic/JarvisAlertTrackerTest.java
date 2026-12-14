package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class JarvisAlertTrackerTest {
    private static List<JarvisAlert> alerts(JarvisAlertTracker.Result result) {
        return result.events().stream().map(JarvisEvent::alert).toList();
    }

    /** A tracker that has already seen {@code percent}, without having fired anything yet. */
    private static JarvisAlertTracker at(int percent) {
        return JarvisAlertTracker.INITIAL.update(percent).next();
    }

    @Test
    void firesEachThresholdOnce() {
        JarvisAlertTracker.Result first = at(100).update(39);
        assertEquals(List.of(JarvisAlert.POWER_40), alerts(first));
        JarvisAlertTracker.Result second = first.next().update(38);
        assertEquals(List.of(), alerts(second));
    }

    @Test
    void rearmsAfterFivePoints() {
        JarvisAlertTracker fired = at(100).update(39).next();
        assertEquals(List.of(JarvisAlert.POWER_40), alerts(fired.update(45).next().update(39)));
        assertEquals(List.of(), alerts(fired.update(43).next().update(39)));
    }

    @Test
    void oscillatingAroundAThresholdFiresOnce() {
        JarvisAlertTracker tracker = at(41);
        int fired = 0;
        for (int i = 0; i < 20; i++) {
            JarvisAlertTracker.Result result = tracker.update(i % 2 == 0 ? 39 : 41);
            fired += result.events().size();
            tracker = result.next();
        }
        assertEquals(1, fired);
    }

    @Test
    void bigDropFiresAllCrossed() {
        assertEquals(List.of(JarvisAlert.POWER_40, JarvisAlert.POWER_20, JarvisAlert.POWER_15),
            alerts(at(50).update(14)));
    }

    @Test
    void countdownAt13_11_7() {
        JarvisAlertTracker tracker = at(14);
        JarvisAlertTracker.Result r13 = tracker.update(12);
        assertEquals(List.of(new JarvisEvent(JarvisAlert.COUNTDOWN, 13)), r13.events());
        JarvisAlertTracker.Result r11 = r13.next().update(10);
        assertEquals(List.of(new JarvisEvent(JarvisAlert.COUNTDOWN, 11)), r11.events());
        JarvisAlertTracker.Result r9 = r11.next().update(9);
        assertEquals(List.of(), r9.events());
        JarvisAlertTracker.Result r7 = r9.next().update(6);
        assertEquals(List.of(new JarvisEvent(JarvisAlert.COUNTDOWN, 7)), r7.events());
    }

    @Test
    void countdownStepsRearmIndependently() {
        JarvisAlertTracker low = at(14).update(6).next();
        // Back up to 12 re-arms 7 only (12 >= 7 + 5), not 11 or 13.
        JarvisAlertTracker.Result again = low.update(12).next().update(6);
        assertEquals(List.of(new JarvisEvent(JarvisAlert.COUNTDOWN, 7)), again.events());
    }

    @Test
    void criticalBelowFive() {
        JarvisAlertTracker tracker = at(6);
        assertEquals(List.of(), alerts(tracker.update(5)));
        assertEquals(List.of(JarvisAlert.POWER_CRITICAL_5), alerts(tracker.update(4)));
    }

    @Test
    void backupAtZero() {
        // Percent counts the reserve, so it never reads 0 while backup power remains: the backup flag drives the alert.
        JarvisAlertTracker tracker = at(3);
        assertEquals(List.of(), alerts(tracker.update(2, false)));
        JarvisAlertTracker.Result backup = tracker.update(2, true);
        assertEquals(List.of(JarvisAlert.BACKUP_POWER), alerts(backup));
        assertEquals(List.of(), alerts(backup.next().update(2, true)));
        assertEquals(List.of(), alerts(backup.next().update(3, false).next().update(2, true)));
    }

    @Test
    void backupRearmsAtFivePercent() {
        JarvisAlertTracker backup = at(3).update(2, true).next();
        JarvisAlertTracker.Result again = backup.update(5, false).next().update(2, true);
        assertEquals(List.of(JarvisAlert.BACKUP_POWER), alerts(again));
    }

    @Test
    void fullDrainFiresEverythingInOrder() {
        JarvisAlertTracker tracker = at(100);
        java.util.ArrayList<JarvisEvent> all = new java.util.ArrayList<>();
        for (int p = 99; p >= 1; p--) {
            JarvisAlertTracker.Result r = tracker.update(p, p <= 1);
            all.addAll(r.events());
            tracker = r.next();
        }
        assertEquals(List.of(
            new JarvisEvent(JarvisAlert.POWER_40, 39),
            new JarvisEvent(JarvisAlert.POWER_20, 19),
            new JarvisEvent(JarvisAlert.POWER_15, 14),
            new JarvisEvent(JarvisAlert.COUNTDOWN, 13),
            new JarvisEvent(JarvisAlert.COUNTDOWN, 11),
            new JarvisEvent(JarvisAlert.COUNTDOWN, 7),
            new JarvisEvent(JarvisAlert.POWER_CRITICAL_5, 4),
            new JarvisEvent(JarvisAlert.BACKUP_POWER, 1)), all);
    }

    @Test
    void firstReadingIsSilentAndDisarmsPassedThresholds() {
        // Putting on a suit at 10 % must not replay every alert above it, nor fire 11 % on a small wobble.
        JarvisAlertTracker.Result first = JarvisAlertTracker.INITIAL.update(10, true);
        assertEquals(List.of(), first.events());
        assertEquals(List.of(), alerts(first.next().update(12).next().update(10)));
        assertEquals(List.of(new JarvisEvent(JarvisAlert.COUNTDOWN, 7)), first.next().update(6).events());
    }
}
