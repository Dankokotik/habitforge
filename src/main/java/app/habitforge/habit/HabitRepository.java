package app.habitforge.habit;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class HabitRepository {

    private final JdbcClient jdbc;

    HabitRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** All of a person's habits, archived ones included, with full history. */
    @Transactional(readOnly = true)
    public List<HabitHistory> findAll(long userId) {
        Map<Long, TreeMap<LocalDate, Integer>> schedules = new HashMap<>();
        jdbc.sql("""
                SELECT s.* FROM habit_schedule s JOIN habit h ON h.id = s.habit_id WHERE h.user_id = ?""")
                .param(userId).query(row -> {
                    schedules.computeIfAbsent(row.getLong("habit_id"), k -> new TreeMap<>())
                            .put(LocalDate.parse(row.getString("from_date")), row.getInt("days"));
                });
        Map<Long, TreeSet<LocalDate>> checks = new HashMap<>();
        jdbc.sql("SELECT c.* FROM habit_check c JOIN habit h ON h.id = c.habit_id WHERE h.user_id = ?")
                .param(userId).query(row -> {
                    checks.computeIfAbsent(row.getLong("habit_id"), k -> new TreeSet<>())
                            .add(LocalDate.parse(row.getString("day")));
                });
        return jdbc.sql("SELECT * FROM habit WHERE user_id = ? ORDER BY id").param(userId)
                .query((row, n) -> new Habit(row.getLong("id"), row.getString("name"), row.getString("icon"),
                        LocalDate.parse(row.getString("start_date")), row.getInt("archived") == 1))
                .list().stream()
                .map(h -> new HabitHistory(h, schedules.getOrDefault(h.id(), new TreeMap<>()),
                        checks.getOrDefault(h.id(), new TreeSet<>())))
                .toList();
    }

    public HabitHistory find(long userId, long habitId) {
        return findAll(userId).stream().filter(h -> h.habit().id() == habitId).findFirst()
                .orElseThrow(NotFoundException::new);
    }

    @Transactional
    public long create(long userId, String name, String icon, LocalDate start, int days) {
        long id = jdbc.sql("INSERT INTO habit (user_id, name, icon, start_date) VALUES (?, ?, ?, ?) RETURNING id")
                .params(userId, name, icon, start.toString()).query(Long.class).single();
        schedule(id, start, days);
        return id;
    }

    @Transactional
    public void update(HabitHistory old, String name, String icon, LocalDate start, int days, LocalDate today) {
        long id = old.habit().id();
        // The start cannot be later than the first mark, or that mark would drop out of the records.
        LocalDate from = old.done().isEmpty() || start.isBefore(old.done().first()) ? start : old.done().first();
        jdbc.sql("UPDATE habit SET name = ?, icon = ?, start_date = ? WHERE id = ?")
                .params(name, icon, from.toString(), id).update();
        if (!old.habit().archived() && days != old.days()) {
            schedule(id, today, days);
        }
    }

    @Transactional
    public void setArchived(HabitHistory old, boolean archived, LocalDate today) {
        if (old.habit().archived() == archived) {
            return;
        }
        jdbc.sql("UPDATE habit SET archived = ? WHERE id = ?").params(archived ? 1 : 0, old.habit().id()).update();
        schedule(old.habit().id(), today, archived ? 0 : old.days());
    }

    public void delete(long habitId) {
        jdbc.sql("DELETE FROM habit WHERE id = ?").param(habitId).update();
    }

    public void setDone(long habitId, LocalDate day, boolean done) {
        jdbc.sql(done ? "INSERT INTO habit_check (habit_id, day) VALUES (?, ?) ON CONFLICT DO NOTHING"
                        : "DELETE FROM habit_check WHERE habit_id = ? AND day = ?")
                .params(habitId, day.toString()).update();
    }

    private void schedule(long habitId, LocalDate from, int days) {
        jdbc.sql("""
                INSERT INTO habit_schedule (habit_id, from_date, days) VALUES (?, ?, ?)
                ON CONFLICT (habit_id, from_date) DO UPDATE SET days = excluded.days""")
                .params(habitId, from.toString(), days).update();
    }
}
