package app.habitforge.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Slows down password guessing: after several failures an address waits until the window passes. */
@Component
class LoginThrottle {

    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int PER_ACCOUNT = 6;
    private static final int PER_ADDRESS = 30;

    private record Failures(int count, Instant since) {
    }

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    boolean blocked(String address, String username) {
        return count(address + '|' + username) >= PER_ACCOUNT || count(address) >= PER_ADDRESS;
    }

    void failed(String address, String username) {
        Instant now = clock.instant();
        failures.values().removeIf(f -> expired(f, now));
        add(address + '|' + username, now);
        add(address, now);
    }

    void succeeded(String address, String username) {
        failures.remove(address + '|' + username);
    }

    private void add(String key, Instant now) {
        failures.compute(key, (k, f) -> f == null || expired(f, now)
                ? new Failures(1, now) : new Failures(f.count() + 1, f.since()));
    }

    private int count(String key) {
        Failures f = failures.get(key);
        return f == null || expired(f, clock.instant()) ? 0 : f.count();
    }

    private static boolean expired(Failures f, Instant now) {
        return f.since().plus(WINDOW).isBefore(now);
    }
}
