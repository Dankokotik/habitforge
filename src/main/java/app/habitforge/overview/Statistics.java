package app.habitforge.overview;

import app.habitforge.habit.Habit;
import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitHistory.Tally;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Totals for one week or month. */
public record Statistics(boolean monthly, LocalDate from, LocalDate to, LocalDate today, Tally total, Tally previous,
                         int perfectDays, List<Bar> bars, int scale, List<HabitLine> habits) {

    /** @param planned how many habits were due that day, @param done how many of them were completed */
    public record Bar(LocalDate date, String axis, int done, int planned, boolean future, boolean today,
                      String label) {
    }

    public record HabitLine(Habit habit, Tally tally, int streak, int best) {
    }

    public LocalDate previousStart() {
        return from.minusDays(1);
    }

    public boolean hasNext() {
        return to.isBefore(today);
    }

    /** Difference from the previous period in percentage points, or null if there is nothing to compare with. */
    public Integer change() {
        return previous.planned() == 0 || total.planned() == 0 ? null : total.percent() - previous.percent();
    }

    public static Statistics build(List<HabitHistory> habits, LocalDate today, boolean monthly, LocalDate anyDay) {
        LocalDate day = anyDay == null || anyDay.isAfter(today) ? today : anyDay;
        LocalDate from = monthly ? day.withDayOfMonth(1)
                : day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate to = monthly ? from.plusMonths(1).minusDays(1) : from.plusDays(6);
        LocalDate previousFrom = monthly ? from.minusMonths(1) : from.minusWeeks(1);

        List<Bar> bars = new ArrayList<>();
        int perfect = 0;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            LocalDate date = d;
            int planned = 0;
            int done = 0;
            for (HabitHistory h : habits) {
                if (h.isPlanned(date)) {
                    planned++;
                    done += h.isDone(date) ? 1 : 0;
                }
            }
            boolean future = date.isAfter(today);
            perfect += !future && planned > 0 && done == planned ? 1 : 0;
            String axis = monthly ? (date.getDayOfMonth() == 1 || date.getDayOfMonth() % 5 == 0
                    ? String.valueOf(date.getDayOfMonth()) : "") : Ua.weekday(date);
            bars.add(new Bar(date, axis, done, planned, future, date.equals(today),
                    Ua.day(date) + ": " + (planned == 0 ? "нічого не заплановано"
                            : future ? "заплановано " + planned : done + " з " + planned)));
        }

        List<HabitLine> lines = habits.stream()
                .map(h -> new HabitLine(h.habit(), h.tally(from, to, today), h.currentStreak(today),
                        h.bestStreak(today)))
                .filter(l -> !l.habit().archived() || l.tally().planned() > 0).toList();
        return new Statistics(monthly, from, to, today, sum(habits, from, to, today),
                sum(habits, previousFrom, from.minusDays(1), today), perfect, bars,
                Math.max(1, bars.stream().mapToInt(Bar::planned).max().orElse(1)), lines);
    }

    private static Tally sum(List<HabitHistory> habits, LocalDate from, LocalDate to, LocalDate today) {
        return habits.stream().map(h -> h.tally(from, to, today)).reduce(new Tally(0, 0), Tally::plus);
    }
}
