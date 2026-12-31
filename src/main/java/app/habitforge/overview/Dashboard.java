package app.habitforge.overview;

import app.habitforge.habit.Habit;
import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitHistory.Tally;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Everything the main page shows, computed in one pass over the habit history. */
public record Dashboard(LocalDate today, LocalDate weekStart, List<Day> week, List<Row> rows,
                        List<Tower> skyline, List<HeatCell> heat, List<MonthLabel> months,
                        int todayDone, int todayPlanned, Tally last30, int total, List<Habit> archived) {

    private static final int HEAT_WEEKS = 53;
    private static final int SKYLINE_DAYS = 30;

    public record Day(LocalDate date, String weekday, int number, boolean today) {
    }

    /** @param state planned, extra (off schedule), future or off (the habit does not exist yet or any more) */
    public record Cell(LocalDate date, String state, boolean done, boolean missed, boolean today, String label) {
    }

    public record Row(Habit habit, List<Cell> cells, int streak, Tally week) {
    }

    /** One day = one building, one planned habit = one window. */
    public record Tower(LocalDate date, List<Boolean> windows, int lift, int roof, boolean today, String label) {
        public int columns() {
            return windows.size() > 8 ? 3 : windows.size() > 1 ? 2 : 1;
        }
    }

    public record HeatCell(LocalDate date, int level, boolean today, String label) {
    }

    public record MonthLabel(int column, String name) {
    }

    public LocalDate weekEnd() {
        return weekStart.plusDays(6);
    }

    public boolean currentWeek() {
        return !weekEnd().isBefore(today);
    }

    public static Dashboard build(List<HabitHistory> habits, LocalDate today, LocalDate anyDayOfWeek) {
        LocalDate chosen = anyDayOfWeek == null || anyDayOfWeek.isAfter(today) ? today : anyDayOfWeek;
        LocalDate monday = chosen.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        List<Day> week = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate d = monday.plusDays(i);
            week.add(new Day(d, Ua.weekday(d), d.getDayOfMonth(), d.equals(today)));
        }
        List<Row> rows = habits.stream().filter(h -> !h.habit().archived())
                .map(h -> new Row(h.habit(), week.stream().map(d -> cell(h, d.date(), today)).toList(),
                        h.currentStreak(today), h.tally(monday, monday.plusDays(6), today)))
                .toList();

        List<Tower> skyline = new ArrayList<>();
        for (LocalDate d = today.minusDays(SKYLINE_DAYS - 1); !d.isAfter(today); d = d.plusDays(1)) {
            skyline.add(tower(habits, d, today));
        }

        LocalDate heatStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(HEAT_WEEKS - 1);
        List<HeatCell> heat = new ArrayList<>();
        List<MonthLabel> months = new ArrayList<>();
        for (LocalDate d = heatStart; !d.isAfter(today); d = d.plusDays(1)) {
            heat.add(heatCell(habits, d, today));
            // The label sits above the week in which the month starts.
            if (d.getDayOfMonth() == 1) {
                int column = (int) ((d.toEpochDay() - heatStart.toEpochDay()) / 7) + 1;
                if (column < HEAT_WEEKS) {
                    months.add(new MonthLabel(column, Ua.shortMonth(d)));
                }
            }
        }

        Tower now = skyline.getLast();
        Tally last30 = habits.stream().map(h -> h.tally(today.minusDays(29), today, today))
                .reduce(new Tally(0, 0), Tally::plus);
        return new Dashboard(today, monday, week, rows, skyline, heat, months,
                (int) now.windows().stream().filter(w -> w).count(), now.windows().size(), last30,
                habits.stream().mapToInt(h -> h.done().size()).sum(),
                habits.stream().map(HabitHistory::habit).filter(Habit::archived).toList());
    }

    private static Cell cell(HabitHistory h, LocalDate day, LocalDate today) {
        boolean done = h.isDone(day);
        String state = day.isAfter(today) ? "future"
                : !h.isActive(day) && !done ? "off"
                : h.isPlanned(day) || done ? "planned" : "extra";
        boolean missed = !done && h.isPlanned(day) && day.isBefore(today);
        return new Cell(day, state, done, missed, day.equals(today), h.habit().name() + ", " + Ua.day(day));
    }

    private static Tower tower(List<HabitHistory> habits, LocalDate day, LocalDate today) {
        List<Boolean> windows = habits.stream().filter(h -> h.isPlanned(day) || h.isDone(day))
                .map(h -> h.isDone(day)).toList();
        // Base height and roof shape are decorative but stay the same for each date.
        int mix = (int) Math.floorMod(day.toEpochDay() * 2654435761L >> 7, 1000L);
        return new Tower(day, windows, 14 + mix % 46, mix % 5, day.equals(today), summary(day, windows));
    }

    private static HeatCell heatCell(List<HabitHistory> habits, LocalDate day, LocalDate today) {
        List<Boolean> marks = habits.stream().filter(h -> h.isPlanned(day) || h.isDone(day))
                .map(h -> h.isDone(day)).toList();
        long done = marks.stream().filter(m -> m).count();
        double share = marks.isEmpty() ? 0 : (double) done / marks.size();
        int level = done == 0 ? 0 : share < 0.4 ? 1 : share < 0.7 ? 2 : share < 1 ? 3 : 4;
        return new HeatCell(day, level, day.equals(today), summary(day, marks));
    }

    private static String summary(LocalDate day, List<Boolean> marks) {
        long done = marks.stream().filter(m -> m).count();
        return Ua.full(day) + ": " + (marks.isEmpty() ? "нічого не заплановано" : done + " з " + marks.size());
    }
}
