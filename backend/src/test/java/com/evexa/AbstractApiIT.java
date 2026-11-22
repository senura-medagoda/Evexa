package com.evexa;

import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base class for API integration tests: users, tokens and fluent helpers for the catalog endpoints. */
public abstract class AbstractApiIT extends AbstractIntegrationTest {

    protected static final String PASSWORD = "Passw0rd123";
    protected static final String AUTH = HttpHeaders.AUTHORIZATION;
    protected static final MediaType JSON = MediaType.APPLICATION_JSON;

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    // ---------- users and tokens ----------

    /** Creates an ACTIVE user with the given role and returns a valid access token for it. */
    protected String tokenFor(Role role, String email) throws Exception {
        userRepository.save(User.builder()
                .fullName("Test " + role)
                .email(email)
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .role(role)
                .status(UserStatus.ACTIVE)
                .build());
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(JSON)
                        .content("""
                                {"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected static long id(String responseBody) {
        return ((Number) JsonPath.read(responseBody, "$.id")).longValue();
    }

    protected static Instant futureStart() {
        return Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    // ---------- catalog helpers (each asserts success and returns the new id) ----------

    protected long createVenue(String token, String name, String city) throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizer/venues")
                        .header(AUTH, bearer(token))
                        .contentType(JSON)
                        .content("""
                                {"name":"%s","address":"1 Galle Road","city":"%s"}""".formatted(name, city)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(body);
    }

    protected long addSection(String token, long venueId, String name, int rows, int seatsPerRow) throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizer/venues/{id}/sections", venueId)
                        .header(AUTH, bearer(token))
                        .contentType(JSON)
                        .content("""
                                {"name":"%s","rows":%d,"seatsPerRow":%d}""".formatted(name, rows, seatsPerRow)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(body);
    }

    protected long createEvent(String token, long venueId, String title, String category, Instant start)
            throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizer/events")
                        .header(AUTH, bearer(token))
                        .contentType(JSON)
                        .content(eventJson(venueId, title, category, start, start.plus(3, ChronoUnit.HOURS))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(body);
    }

    protected long addCategory(String token, long eventId, long sectionId, String name, String price)
            throws Exception {
        String body = mockMvc.perform(post("/api/v1/organizer/events/{id}/categories", eventId)
                        .header(AUTH, bearer(token))
                        .contentType(JSON)
                        .content("""
                                {"name":"%s","sectionId":%d,"price":%s}""".formatted(name, sectionId, price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return id(body);
    }

    protected void publish(String token, long eventId) throws Exception {
        mockMvc.perform(post("/api/v1/organizer/events/{id}/publish", eventId)
                        .header(AUTH, bearer(token)))
                .andExpect(status().isOk());
    }

    /** Venue + section + draft event + category + publish, in one call. */
    protected long publishedEvent(String token, String title, String category, String city, Instant start)
            throws Exception {
        long venueId = createVenue(token, title + " Hall", city);
        long sectionId = addSection(token, venueId, "Main", 2, 5);
        long eventId = createEvent(token, venueId, title, category, start);
        addCategory(token, eventId, sectionId, "Standard", "5000.00");
        publish(token, eventId);
        return eventId;
    }

    protected static String eventJson(long venueId, String title, String category, Instant start, Instant end) {
        return """
                {"title":"%s","description":"Great show","category":"%s","venueId":%d,"startTime":"%s","endTime":"%s"}"""
                .formatted(title, category, venueId, start, end);
    }
}