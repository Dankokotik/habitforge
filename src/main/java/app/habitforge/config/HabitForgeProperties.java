package app.habitforge.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param setupCode код для першого акаунта; якщо порожній, сайт вигадує його сам і пише в логи */
@ConfigurationProperties("habitforge")
public record HabitForgeProperties(Path dataDir, int backupsToKeep, String setupCode) {
}
