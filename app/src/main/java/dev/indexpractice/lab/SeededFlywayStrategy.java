package dev.indexpractice.lab;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Migrations need the generated data. On an empty database the app starts without them
 * and tells you to run `lab seed`; the lab wrapper restarts the app after seeding.
 */
@Configuration
public class SeededFlywayStrategy {
    private static final Logger log = LoggerFactory.getLogger(SeededFlywayStrategy.class);

    @Bean
    FlywayMigrationStrategy flywayMigrationStrategy(DataSource dataSource) {
        return flyway -> {
            Integer seeded = new JdbcTemplate(dataSource).queryForObject(
                    "SELECT count(*) FROM pg_tables WHERE schemaname = 'lab_meta' AND tablename = 'settings'",
                    Integer.class);
            if (seeded == null || seeded == 0) {
                log.warn("The database is empty. Run `lab seed`; migrations are skipped until then.");
                return;
            }
            flyway.migrate();
        };
    }
}
