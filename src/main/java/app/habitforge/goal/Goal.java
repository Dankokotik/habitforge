package app.habitforge.goal;

import java.time.LocalDate;

/** @param habitId the goal's habit, or {@code null} if all habits count */
public record Goal(long id, Long habitId, String title, Kind kind, int target, LocalDate startDate,
                   LocalDate deadline) {
    public enum Kind { COUNT, STREAK }
}
