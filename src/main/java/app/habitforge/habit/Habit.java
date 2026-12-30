package app.habitforge.habit;

import java.time.LocalDate;

public record Habit(long id, String name, String icon, LocalDate startDate, boolean archived) {
}
