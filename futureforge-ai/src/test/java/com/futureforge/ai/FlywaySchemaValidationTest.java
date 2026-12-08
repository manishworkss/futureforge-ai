package com.futureforge.ai;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:flywaydb;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=FALSE;NON_KEYWORDS=USER",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
@DisplayName("Flyway V1+V2+V3 Migration & Hibernate Schema Validation Test")
class FlywaySchemaValidationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Flyway V1, V2, and V3 migrations execute cleanly and pass Hibernate ddl-auto=validate")
    void flywayMigrationsMatchJpaEntities() {
        Integer historyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"success\" = TRUE",
                Integer.class
        );
        assertNotNull(historyCount);
        assertTrue(historyCount >= 3, "Expected V1, V2, and V3 migrations applied successfully");

        Integer attemptsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM assessment_attempts", Integer.class);
        Integer telemetryCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ai_interaction_telemetry", Integer.class);
        assertNotNull(attemptsCount);
        assertNotNull(telemetryCount);
    }
}
