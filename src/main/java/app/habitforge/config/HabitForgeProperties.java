package app.habitforge.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param setupCode code for the first account; if empty, the site makes one up and logs it */
@ConfigurationProperties("habitforge")
public record HabitForgeProperties(Path dataDir, int backupsToKeep, String setupCode) {
}
