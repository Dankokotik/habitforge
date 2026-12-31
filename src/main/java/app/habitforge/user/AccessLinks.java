package app.habitforge.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** One-time links valid for 7 days. The database stores only the token's hash. */
@Repository
public class AccessLinks {

    static final Duration VALID = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();

    /** @param userId whose password is being reset, or {@code null} for an invitation */
    public record Link(Long userId) {
    }

    private final JdbcClient jdbc;
    private final Clock clock;

    AccessLinks(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    static String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String create(Long userId) {
        String token = randomToken();
        jdbc.sql("DELETE FROM access_link WHERE expires_at < ?").param(clock.millis()).update();
        jdbc.sql("INSERT INTO access_link (token_hash, user_id, expires_at) VALUES (?, ?, ?)")
                .params(java.util.Arrays.asList(hash(token), userId, clock.millis() + VALID.toMillis())).update();
        return token;
    }

    public Optional<Link> find(String token) {
        return jdbc.sql("SELECT user_id FROM access_link WHERE token_hash = ? AND expires_at >= ?")
                .params(hash(token), clock.millis())
                .query((row, n) -> {
                    long id = row.getLong("user_id");
                    return new Link(row.wasNull() ? null : id);
                }).optional();
    }

    /** @return true if nobody has used the link yet */
    public boolean use(String token) {
        return jdbc.sql("DELETE FROM access_link WHERE token_hash = ?").param(hash(token)).update() == 1;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
