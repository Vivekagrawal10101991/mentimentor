package com.mentormarketplace.booking;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate {@code ddl-auto=update} does not refresh PostgreSQL CHECK constraints when
 * enum values change. Older local DBs still allow PENDING/ACTIVE/REJECTED and reject
 * {@code payment_pending}, which breaks {@code POST /bookings}.
 */
@Component
@Order(20)
public class BookingStatusCheckConstraintRepair implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BookingStatusCheckConstraintRepair.class);

    private static final String ADD_CONSTRAINT_SQL = """
            ALTER TABLE bookings ADD CONSTRAINT bookings_status_check CHECK (
              (status)::text = ANY (ARRAY[
                'created'::text,
                'payment_pending'::text,
                'confirmed'::text,
                'started'::text,
                'completed'::text,
                'cancelled'::text,
                'failed'::text,
                'mentor_no_show'::text,
                'mentee_no_show'::text
              ])
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public BookingStatusCheckConstraintRepair(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String definition = jdbcTemplate.query(
                    """
                    SELECT pg_get_constraintdef(oid)
                    FROM pg_constraint
                    WHERE conrelid = 'bookings'::regclass
                      AND conname = 'bookings_status_check'
                    """,
                    rs -> rs.next() ? rs.getString(1) : null
            );

            if (definition == null) {
                jdbcTemplate.execute(ADD_CONSTRAINT_SQL);
                log.info("Added bookings_status_check for current BookingStatus values");
                return;
            }

            if (definition.contains("payment_pending") && definition.contains("mentor_no_show")) {
                return;
            }

            jdbcTemplate.execute("ALTER TABLE bookings DROP CONSTRAINT IF EXISTS bookings_status_check");
            jdbcTemplate.execute(ADD_CONSTRAINT_SQL);
            log.warn(
                    "Repaired stale bookings_status_check (was: {}). Booking create should work again.",
                    definition
            );
        } catch (Exception ex) {
            // Non-Postgres or missing table during tests — do not block startup.
            log.debug("Skipping bookings_status_check repair: {}", ex.toString());
        }
    }
}
