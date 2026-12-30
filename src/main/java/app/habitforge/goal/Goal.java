package app.habitforge.goal;

import java.time.LocalDate;

/** @param habitId звичка цілі або {@code null}, якщо рахуються всі звички */
public record Goal(long id, Long habitId, String title, Kind kind, int target, LocalDate startDate,
                   LocalDate deadline) {
    public enum Kind { COUNT, STREAK }
}
