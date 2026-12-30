package app.habitforge.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("habitforge")
public record HabitForgeProperties(Path dataDir, int backupsToKeep) {
}
