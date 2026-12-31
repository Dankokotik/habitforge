package app.habitforge;

import static org.assertj.core.api.Assertions.assertThat;

import app.habitforge.habit.Habit;
import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitHistory.Tally;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class HabitHistoryTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 7);
    private static final int WORKDAYS = 0b0011111;

    /** @param done offsets in days from Monday MON */
    private static HabitHistory habit(Map<LocalDate, Integer> schedule, int... done) {
        TreeSet<LocalDate> days = new TreeSet<>();
        Arrays.stream(done).forEach(d -> days.add(MON.plusDays(d)));
        return new HabitHistory(new Habit(1, "x", "x", MON, false), new TreeMap<>(schedule), days);
    }

    @Test
    void todayNotDoneYetKeepsStreak() {
        HabitHistory h = habit(Map.of(MON, HabitHistory.EVERY_DAY), 0, 1, 2);
        assertThat(h.currentStreak(MON.plusDays(3))).isEqualTo(3);
        assertThat(h.currentStreak(MON.plusDays(4))).isZero();
        assertThat(h.bestStreak(MON.plusDays(4))).isEqualTo(3);
    }

    @Test
    void unplannedDaysDoNotBreakStreak() {
        HabitHistory h = habit(Map.of(MON, WORKDAYS), 0, 1, 2, 3, 4, 7);
        assertThat(h.currentStreak(MON.plusDays(7))).isEqualTo(6);
    }

    @Test
    void extraDayExtendsStreakButNotThePlan() {
        HabitHistory h = habit(Map.of(MON, WORKDAYS), 4, 5);
        LocalDate sunday = MON.plusDays(6);
        assertThat(h.currentStreak(sunday)).isEqualTo(2);
        assertThat(h.tally(MON, sunday, sunday)).isEqualTo(new Tally(1, 5));
    }

    @Test
    void newScheduleDoesNotRewriteThePast() {
        HabitHistory h = habit(Map.of(MON, WORKDAYS, MON.plusDays(7), HabitHistory.EVERY_DAY), 0, 1, 2, 3, 4, 7);
        assertThat(h.currentStreak(MON.plusDays(7))).isEqualTo(6);
        assertThat(h.isPlanned(MON.plusDays(5))).isFalse();
        assertThat(h.isPlanned(MON.plusDays(12))).isTrue();
    }

    @Test
    void pauseNeitherCountsNorBreaks() {
        HabitHistory h = habit(Map.of(MON, HabitHistory.EVERY_DAY, MON.plusDays(2), 0,
                MON.plusDays(10), HabitHistory.EVERY_DAY), 0, 1, 10);
        assertThat(h.currentStreak(MON.plusDays(10))).isEqualTo(3);
        assertThat(h.isActive(MON.plusDays(5))).isFalse();
        assertThat(h.days()).isEqualTo(HabitHistory.EVERY_DAY);
    }

    @Test
    void tallyIgnoresFutureAndPendingToday() {
        HabitHistory h = habit(Map.of(MON, HabitHistory.EVERY_DAY), 0);
        assertThat(h.tally(MON.minusDays(9), MON.plusDays(6), MON.plusDays(2))).isEqualTo(new Tally(1, 2));
    }

    @Test
    void streakInsidePeriodMayStartEarlier() {
        HabitHistory h = habit(Map.of(MON, HabitHistory.EVERY_DAY), 0, 1, 2, 3, 4);
        LocalDate today = MON.plusDays(20);
        assertThat(h.bestStreak(MON.plusDays(3), today, today)).isEqualTo(5);
        assertThat(h.bestStreak(MON.plusDays(6), today, today)).isZero();
    }
}
