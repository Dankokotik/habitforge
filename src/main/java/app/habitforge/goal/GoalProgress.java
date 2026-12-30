package app.habitforge.goal;

import app.habitforge.habit.HabitHistory;
import app.habitforge.overview.Ua;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

public record GoalProgress(Goal goal, String icon, String scope, int value, boolean achieved, boolean overdue,
                           String note) {

    public int percent() {
        return Math.min(100, (int) Math.floor(100.0 * value / goal.target()));
    }

    static GoalProgress of(Goal goal, List<HabitHistory> habits, LocalDate today) {
        LocalDate end = goal.deadline() == null || goal.deadline().isAfter(today) ? today : goal.deadline();
        HabitHistory habit = habits.stream()
                .filter(h -> goal.habitId() != null && h.habit().id() == goal.habitId()).findFirst().orElse(null);
        int value = goal.kind() == Goal.Kind.STREAK && habit != null
                ? habit.bestStreak(goal.startDate(), end, today)
                : habits.stream().filter(h -> habit == null || h == habit)
                        .mapToInt(h -> h.doneBetween(goal.startDate(), end)).sum();
        boolean achieved = value >= goal.target();
        boolean overdue = !achieved && goal.deadline() != null && goal.deadline().isBefore(today);
        return new GoalProgress(goal, habit == null ? "✳" : habit.habit().icon(),
                habit == null ? "Усі звички" : habit.habit().name(), value, achieved, overdue,
                note(goal, value, achieved, overdue, today));
    }

    private static String note(Goal goal, int value, boolean achieved, boolean overdue, LocalDate today) {
        if (achieved) {
            return "Досягнуто";
        }
        int left = goal.target() - value;
        String rest = "Лишилось " + (goal.kind() == Goal.Kind.STREAK ? Ua.days(left)
                : left + " " + Ua.plural(left, "раз", "рази", "разів"));
        if (overdue) {
            return "Термін минув " + Ua.full(goal.deadline());
        }
        if (goal.deadline() == null) {
            return rest;
        }
        long days = ChronoUnit.DAYS.between(today, goal.deadline());
        return rest + ". Термін: " + Ua.full(goal.deadline())
                + (days == 0 ? ", сьогодні" : ", через " + Ua.days(days));
    }
}
