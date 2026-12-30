package app.habitforge.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

/** Уся база лежить в одному файлі, тому її легко копіювати й переносити. */
@Configuration
class DatabaseConfig {

    @Bean
    HikariDataSource dataSource(HabitForgeProperties properties) throws IOException {
        Files.createDirectories(properties.dataDir());

        SQLiteConfig sqlite = new SQLiteConfig();
        sqlite.enforceForeignKeys(true);
        sqlite.setJournalMode(SQLiteConfig.JournalMode.WAL);
        sqlite.setSynchronous(SQLiteConfig.SynchronousMode.FULL);
        sqlite.setBusyTimeout(5000);
        SQLiteDataSource source = new SQLiteDataSource(sqlite);
        source.setUrl("jdbc:sqlite:" + properties.dataDir().resolve("habitforge.db"));

        // SQLite дозволяє лише одного записувача, а для кількох людей одного з'єднання досить.
        HikariConfig pool = new HikariConfig();
        pool.setDataSource(source);
        pool.setMaximumPoolSize(1);
        return new HikariDataSource(pool);
    }
}
