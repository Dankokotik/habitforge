package app.habitforge.overview;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Ukrainian dates and plural forms for templates: {@code @ua.days(5)} → "5 днів". */
@Component("ua")
public class Ua {

    private static final Locale UK = Locale.of("uk", "UA");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", UK);
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofPattern("d MMMM yyyy", UK);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("LLLL yyyy", UK);
    private static final List<String> SHORT = List.of("пн", "вт", "ср", "чт", "пт", "сб", "нд");
    private static final List<String> MONTHS = List.of("січ", "лют", "бер", "кві", "тра", "чер",
            "лип", "сер", "вер", "жов", "лис", "гру");

    public static String day(LocalDate date) {
        return DAY.format(date);
    }

    public static String full(LocalDate date) {
        return FULL.format(date);
    }

    public static String month(LocalDate date) {
        String text = MONTH.format(date);
        return text.substring(0, 1).toUpperCase(UK) + text.substring(1);
    }

    public static String shortMonth(LocalDate date) {
        return MONTHS.get(date.getMonthValue() - 1);
    }

    public static String weekday(LocalDate date) {
        return SHORT.get(date.getDayOfWeek().getValue() - 1);
    }

    public static String weekday(int number) {
        return SHORT.get(number - 1);
    }

    /** "29 грудня – 4 січня" or "5–11 січня". */
    public static String range(LocalDate from, LocalDate to) {
        return from.getMonth() == to.getMonth()
                ? from.getDayOfMonth() + "–" + day(to)
                : day(from) + " – " + day(to);
    }

    public static String days(long n) {
        return n + " " + plural(n, "день", "дні", "днів");
    }

    public static String plural(long n, String one, String few, String many) {
        long tens = n % 100;
        long units = n % 10;
        if (tens >= 11 && tens <= 14) {
            return many;
        }
        return units == 1 ? one : units >= 2 && units <= 4 ? few : many;
    }
}
