package app.habitforge.config;

import app.habitforge.goal.Goal;
import app.habitforge.goal.GoalRepository;
import app.habitforge.habit.HabitHistory;
import app.habitforge.habit.HabitRepository;
import app.habitforge.user.Accounts;
import app.habitforge.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Random;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Made-up data for looking around. Active only in the demo profile, with its own database. */
@Component
@Profile("demo")
class DemoData implements ApplicationRunner {

    private final UserRepository users;
    private final Accounts accounts;
    private final HabitRepository habits;
    private final GoalRepository goals;
    private final Clock clock;

    DemoData(UserRepository users, Accounts accounts, HabitRepository habits, GoalRepository goals, Clock clock) {
        this.users = users;
        this.accounts = accounts;
        this.habits = habits;
        this.goals = goals;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!users.isEmpty()) {
            return;
        }
        long user = accounts.create("demo", "demo12345", true, "Europe/Kyiv");
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Europe/Kyiv")));
        Random random = new Random(7);
        long read = habit(user, "Читати 1 годину", "📖", 330, HabitHistory.EVERY_DAY, 0.82, 12, true, today, random);
        habit(user, "Пити воду", "💧", 290, HabitHistory.EVERY_DAY, 0.88, 23, true, today, random);
        long push = habit(user, "100 віджимань", "💪", 210, 0b0010101, 0.75, 9, false, today, random);
        habit(user, "Код без телефона", "💻", 150, 0b0011111, 0.7, 4, false, today, random);
        habit(user, "Лягти до півночі", "😴", 90, HabitHistory.EVERY_DAY, 0.6, 0, false, today, random);
        goals.create(user, read, "Місяць читання без пропусків", Goal.Kind.STREAK, 30, today.minusDays(12),
                today.plusDays(25));
        goals.create(user, push, "50 тренувань", Goal.Kind.COUNT, 50, today.minusDays(80), null);
        goals.create(user, null, "500 виконаних справ", Goal.Kind.COUNT, 500, today.minusDays(200), null);
    }

    private long habit(long user, String name, String icon, int age, int days, double chance, int solidDays,
                       boolean doneToday, LocalDate today, Random random) {
        LocalDate start = today.minusDays(age);
        long id = habits.create(user, name, icon, start, days);
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) {
            boolean planned = (days & HabitHistory.bit(d.getDayOfWeek())) != 0;
            boolean solid = d.isAfter(today.minusDays(solidDays + 1L));
            if (planned && (d.equals(today) ? doneToday : solid || random.nextDouble() < chance)) {
                habits.setDone(id, d, true);
            }
        }
        return id;
    }
}
