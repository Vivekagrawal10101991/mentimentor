package com.mentormarketplace.notification;

import java.util.Arrays;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate {@code ddl-auto=update} does not refresh PostgreSQL CHECK constraints when
 * {@link NotificationEventType} gains values. Stale local DBs reject inserts for new events
 * (e.g. {@code LEARNING_REQUEST_CREATED_ADMIN}).
 */
@Component
@Order(21)
public class NotificationEventTypeCheckConstraintRepair implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventTypeCheckConstraintRepair.class);

    private static final String[] TABLES = {
            "notification_deliveries",
            "in_app_notifications"
    };

    private final JdbcTemplate jdbcTemplate;

    public NotificationEventTypeCheckConstraintRepair(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        String allowed = Arrays.stream(NotificationEventType.values())
                .map(Enum::name)
                .map(name -> "'" + name + "'::text")
                .collect(Collectors.joining(",\n                "));

        for (String table : TABLES) {
            repairTable(table, allowed);
        }
    }

    private void repairTable(String table, String allowedListSql) {
        String constraintName = table + "_event_type_check";
        String addSql = """
                ALTER TABLE %s ADD CONSTRAINT %s CHECK (
                  (event_type)::text = ANY (ARRAY[
                    %s
                  ])
                )
                """.formatted(table, constraintName, allowedListSql);

        try {
            String definition = jdbcTemplate.query(
                    """
                    SELECT pg_get_constraintdef(oid)
                    FROM pg_constraint
                    WHERE conrelid = ?::regclass
                      AND conname = ?
                    """,
                    rs -> rs.next() ? rs.getString(1) : null,
                    table,
                    constraintName
            );

            if (definition == null) {
                // Hibernate may have created the constraint under a different name, or none.
                dropAnyEventTypeChecks(table);
                jdbcTemplate.execute(addSql);
                log.info("Added {} for current NotificationEventType values", constraintName);
                return;
            }

            if (definition.contains("LEARNING_REQUEST_CREATED_ADMIN")
                    && definition.contains("MENTOR_AVAILABILITY_MATCHED")) {
                return;
            }

            jdbcTemplate.execute("ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + constraintName);
            dropAnyEventTypeChecks(table);
            jdbcTemplate.execute(addSql);
            log.warn(
                    "Repaired stale {} (was missing new event types). Notification inserts should work again.",
                    constraintName
            );
        } catch (Exception ex) {
            // Non-Postgres or missing table during tests — do not block startup.
            log.debug("Skipping {} repair: {}", constraintName, ex.toString());
        }
    }

    private void dropAnyEventTypeChecks(String table) {
        try {
            jdbcTemplate.query(
                    """
                    SELECT conname
                    FROM pg_constraint
                    WHERE conrelid = ?::regclass
                      AND contype = 'c'
                      AND pg_get_constraintdef(oid) ILIKE '%event_type%'
                    """,
                    (rs) -> {
                        while (rs.next()) {
                            String name = rs.getString(1);
                            jdbcTemplate.execute(
                                    "ALTER TABLE " + table + " DROP CONSTRAINT IF EXISTS " + name
                            );
                        }
                        return null;
                    },
                    table
            );
        } catch (Exception ignored) {
            // best-effort
        }
    }
}
