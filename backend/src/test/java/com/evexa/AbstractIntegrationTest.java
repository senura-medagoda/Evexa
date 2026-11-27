package com.evexa;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestGatewayConfiguration.class})public abstract class AbstractIntegrationTest {

    /** Children before parents, so foreign keys never block a delete. Add new tables here. */
    private static final List<String> TABLES_IN_DELETE_ORDER = List.of(
            "tickets", "payments", "booking_items", "event_seats", "bookings",
            "ticket_categories", "events", "venue_seats", "venue_sections", "venues", "users");
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    protected void resetDatabase() {
        for (String table : TABLES_IN_DELETE_ORDER) {
            jdbcTemplate.execute("DELETE FROM " + table);
        }
    }
}