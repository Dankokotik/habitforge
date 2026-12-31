package app.habitforge.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Makes a consistent copy of the database in {@code <data>/backups} every night and removes the oldest ones. */
@Component
public class BackupJob {

    private static final Logger log = LoggerFactory.getLogger(BackupJob.class);

    private final JdbcClient jdbc;
    private final HabitForgeProperties properties;
    private final Clock clock;

    BackupJob(JdbcClient jdbc, HabitForgeProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "0 30 1 * * *", zone = "UTC")
    public void run() throws IOException {
        Path dir = Files.createDirectories(properties.dataDir().resolve("backups"));
        Path target = dir.resolve("habitforge-" + LocalDate.now(clock) + ".db");
        Path unfinished = dir.resolve("unfinished.tmp");
        Files.deleteIfExists(unfinished);
        jdbc.sql("VACUUM INTO ?").param(unfinished.toString()).update();
        Files.move(unfinished, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        List<Path> copies;
        try (var files = Files.list(dir)) {
            copies = files.filter(f -> f.getFileName().toString().matches("habitforge-\\d{4}-\\d\\d-\\d\\d\\.db"))
                    .sorted(Comparator.reverseOrder()).toList();
        }
        for (Path old : copies.stream().skip(properties.backupsToKeep()).toList()) {
            Files.delete(old);
        }
        log.info("Backup saved: {}", target);
    }
}
