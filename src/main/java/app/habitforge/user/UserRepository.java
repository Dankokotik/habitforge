package app.habitforge.user;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private final JdbcClient jdbc;

    UserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean isEmpty() {
        return jdbc.sql("SELECT count(*) FROM app_user").query(Integer.class).single() == 0;
    }

    public List<AppUser> findAll() {
        return jdbc.sql("SELECT * FROM app_user ORDER BY id").query(UserRepository::map).list();
    }

    public Optional<AppUser> findById(long id) {
        return jdbc.sql("SELECT * FROM app_user WHERE id = ?").param(id).query(UserRepository::map).optional();
    }

    public Optional<AppUser> findByUsername(String username) {
        return jdbc.sql("SELECT * FROM app_user WHERE username = ?").param(username)
                .query(UserRepository::map).optional();
    }

    /** @return the new user's id, or empty if the name is taken */
    public Optional<Long> create(String username, String passwordHash, boolean admin, ZoneId zone) {
        return jdbc.sql("""
                INSERT INTO app_user (username, password_hash, admin, time_zone) VALUES (?, ?, ?, ?)
                ON CONFLICT (username) DO NOTHING RETURNING id""")
                .params(username, passwordHash, admin ? 1 : 0, zone.getId())
                .query(Long.class).optional();
    }

    public void updatePassword(long id, String passwordHash) {
        jdbc.sql("UPDATE app_user SET password_hash = ? WHERE id = ?").params(passwordHash, id).update();
    }

    public void updateTimeZone(long id, ZoneId zone) {
        jdbc.sql("UPDATE app_user SET time_zone = ? WHERE id = ?").params(zone.getId(), id).update();
    }

    public void delete(long id) {
        jdbc.sql("DELETE FROM app_user WHERE id = ?").param(id).update();
    }

    /** The "remember me" key lives in the database so that a server restart does not sign people out. */
    public String rememberMeKey() {
        jdbc.sql("INSERT INTO app_setting (name, value) VALUES ('remember-me', ?) ON CONFLICT DO NOTHING")
                .param(AccessLinks.randomToken()).update();
        return jdbc.sql("SELECT value FROM app_setting WHERE name = 'remember-me'").query(String.class).single();
    }

    private static AppUser map(ResultSet row, int n) throws SQLException {
        return new AppUser(row.getLong("id"), row.getString("username"), row.getString("password_hash"),
                row.getInt("admin") == 1, ZoneId.of(row.getString("time_zone")));
    }
}
