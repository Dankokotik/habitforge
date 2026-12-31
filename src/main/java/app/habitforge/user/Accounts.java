package app.habitforge.user;

import app.habitforge.config.HabitForgeProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.DateTimeException;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Accounts {

    /** An error whose text is shown to the person in the form. */
    public static class Rejected extends RuntimeException {
        Rejected(String message) {
            super(message);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(Accounts.class);
    static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Kyiv");

    private final UserRepository users;
    private final AccessLinks links;
    private final PasswordEncoder passwords;
    /** Without the code from the logs, anyone who found the server's address could become the first admin. */
    private final String setupCode;

    Accounts(UserRepository users, AccessLinks links, PasswordEncoder passwords, HabitForgeProperties properties) {
        this.users = users;
        this.links = links;
        this.passwords = passwords;
        String chosen = properties.setupCode();
        this.setupCode = chosen == null || chosen.isBlank() ? AccessLinks.randomToken().substring(0, 12) : chosen.strip();
    }

    @EventListener(ApplicationReadyEvent.class)
    void announceSetup() {
        if (users.isEmpty()) {
            log.info("First run. Create your account at /setup?code={}", setupCode);
        }
    }

    boolean needsSetup() {
        return users.isEmpty();
    }

    @Transactional
    public synchronized void setUp(String code, String username, String password, String zone) {
        if (!users.isEmpty()) {
            throw new Rejected("Акаунт адміністратора вже створено. Увійдіть.");
        }
        if (!MessageDigest.isEqual(setupCode.getBytes(StandardCharsets.UTF_8),
                code.strip().getBytes(StandardCharsets.UTF_8))) {
            throw new Rejected("Код не підходить. Скопіюйте його з логів сервера.");
        }
        create(username, password, true, zone);
    }

    @Transactional
    public void join(String token, String username, String password, String zone) {
        AccessLinks.Link link = links.find(token).orElseThrow(Accounts::expired);
        if (link.userId() == null) {
            create(username, password, false, zone);
        } else {
            users.updatePassword(link.userId(), encode(password));
        }
        if (!links.use(token)) {
            throw expired();
        }
    }

    void changePassword(AppUser user, String current, String next) {
        if (!passwords.matches(current, user.passwordHash())) {
            throw new Rejected("Поточний пароль не підходить.");
        }
        users.updatePassword(user.id(), encode(next));
    }

    static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException e) {
            return DEFAULT_ZONE;
        }
    }

    public long create(String username, String password, boolean admin, String zone) {
        String name = AppUser.normalize(username);
        if (!name.matches("[\\p{L}\\p{N}._-]{2,32}")) {
            throw new Rejected("Ім'я: від 2 до 32 символів, лише літери, цифри, крапка, дефіс або підкреслення.");
        }
        return users.create(name, encode(password), admin, zone(zone))
                .orElseThrow(() -> new Rejected("Таке ім'я вже зайняте."));
    }

    private String encode(String password) {
        if (password.length() < 8) {
            throw new Rejected("Пароль має містити щонайменше 8 символів.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new Rejected("Пароль задовгий: до 72 латинських або 36 українських символів.");
        }
        return passwords.encode(password);
    }

    private static Rejected expired() {
        return new Rejected("Посилання вже використане або застаріло. Попросіть нове.");
    }
}
