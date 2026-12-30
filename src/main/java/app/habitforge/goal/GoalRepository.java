package app.habitforge.goal;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class GoalRepository {

    private final JdbcClient jdbc;

    GoalRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Goal> findAll(long userId) {
        return jdbc.sql("SELECT * FROM goal WHERE user_id = ? ORDER BY id").param(userId).query((row, n) -> {
            long habitId = row.getLong("habit_id");
            Long habit = row.wasNull() ? null : habitId;
            String deadline = row.getString("deadline");
            return new Goal(row.getLong("id"), habit, row.getString("title"),
                    Goal.Kind.valueOf(row.getString("kind")), row.getInt("target"),
                    LocalDate.parse(row.getString("start_date")), deadline == null ? null : LocalDate.parse(deadline));
        }).list();
    }

    public void create(long userId, Long habitId, String title, Goal.Kind kind, int target, LocalDate start,
                       LocalDate deadline) {
        jdbc.sql("""
                INSERT INTO goal (user_id, habit_id, title, kind, target, start_date, deadline)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")
                .params(Arrays.asList(userId, habitId, title, kind.name(), target, start.toString(),
                        deadline == null ? null : deadline.toString())).update();
    }

    public void delete(long userId, long id) {
        jdbc.sql("DELETE FROM goal WHERE id = ? AND user_id = ?").params(id, userId).update();
    }
}
