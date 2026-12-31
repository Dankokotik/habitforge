package app.habitforge.habit;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.NavigableMap;
import java.util.NavigableSet;

/**
 * A habit with its schedule and marks. All the rules live here:
 * <ul>
 *   <li>a completed day extends the streak, even if it is off schedule;</li>
 *   <li>a missed scheduled day breaks the streak, a day off schedule does not affect it;</li>
 *   <li>today, while not done yet, is not a miss.</li>
 * </ul>
 */
public record HabitHistory(Habit habit, NavigableMap<LocalDate, Integer> schedule, NavigableSet<LocalDate> done) {

    public static final int EVERY_DAY = 0b1111111;

    /** {@code done} out of {@code planned} scheduled days completed. */
    public record Tally(int done, int planned) {
        public Tally plus(Tally other) {
            return new Tally(done + other.done, planned + other.planned);
        }

        public int percent() {
            return planned == 0 ? 0 : (int) Math.floor(100.0 * done / planned);
        }
    }

    public boolean isPlanned(LocalDate day) {
        if (day.isBefore(habit.startDate())) {
            return false;
        }
        var entry = schedule.floorEntry(day);
        if (entry == null) {
            entry = schedule.firstEntry();
        }
        return entry != null && (entry.getValue() & bit(day.getDayOfWeek())) != 0;
    }

    public boolean isDone(LocalDate day) {
        return done.contains(day);
    }

    /** Whether the habit existed that day: before its start or during a pause there is nothing to mark. */
    public boolean isActive(LocalDate day) {
        if (day.isBefore(habit.startDate())) {
            return false;
        }
        var entry = schedule.floorEntry(day);
        return entry == null || entry.getValue() != 0;
    }

    public int days() {
        // A paused habit shows the schedule it had before the pause.
        return schedule.descendingMap().values().stream().filter(d -> d != 0).findFirst().orElse(EVERY_DAY);
    }

    public Tally tally(LocalDate from, LocalDate to, LocalDate today) {
        int doneDays = 0;
        int planned = 0;
        LocalDate last = to.isAfter(today) ? today : to;
        LocalDate first = from.isBefore(habit.startDate()) ? habit.startDate() : from;
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            if (isPlanned(day) && (isDone(day) || day.isBefore(today))) {
                planned++;
                doneDays += isDone(day) ? 1 : 0;
            }
        }
        return new Tally(doneDays, planned);
    }

    public int currentStreak(LocalDate today) {
        int streak = 0;
        for (LocalDate day = today; !day.isBefore(habit.startDate()); day = day.minusDays(1)) {
            if (isDone(day)) {
                streak++;
            } else if (isPlanned(day) && !day.equals(today)) {
                break;
            }
        }
        return streak;
    }

    public int bestStreak(LocalDate today) {
        return bestStreak(habit.startDate(), today, today);
    }

    /** The longest streak the habit reached within the period; it may have started earlier. */
    public int bestStreak(LocalDate from, LocalDate to, LocalDate today) {
        int streak = 0;
        int best = 0;
        LocalDate last = to.isAfter(today) ? today : to;
        for (LocalDate day = habit.startDate(); !day.isAfter(last); day = day.plusDays(1)) {
            if (isDone(day)) {
                streak++;
            } else if (isPlanned(day) && !day.equals(today)) {
                streak = 0;
            }
            if (!day.isBefore(from)) {
                best = Math.max(best, streak);
            }
        }
        return best;
    }

    public int doneBetween(LocalDate from, LocalDate to) {
        return to.isBefore(from) ? 0 : done.subSet(from, true, to, true).size();
    }

    public static int bit(DayOfWeek day) {
        return 1 << (day.getValue() - 1);
    }
}
