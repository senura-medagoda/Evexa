package com.evexa.controller;

import com.evexa.AbstractApiIT;
import com.evexa.model.enums.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrganizerEventControllerIT extends AbstractApiIT {

    // ---------- creating events ----------

    @Test
    @DisplayName("an organizer creates a draft event at their own venue")
    void createEvent_returns201Draft() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        Instant start = futureStart();

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(eventJson(venueId, "Rock Night", "CONCERT", start, start.plus(3, ChronoUnit.HOURS))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Rock Night"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.venue.name").value("Grand Hall"))
                .andExpect(jsonPath("$.organizerName").isNotEmpty())
                .andExpect(jsonPath("$.categories", hasSize(0)));
    }

    @Test
    @DisplayName("an organizer cannot create an event at someone else's venue")
    void createEvent_withOtherOrganizersVenue_returns404() throws Exception {
        String owner = tokenFor(Role.ORGANIZER, "owner@example.com");
        String stranger = tokenFor(Role.ORGANIZER, "stranger@example.com");
        long venueId = createVenue(owner, "Grand Hall", "Colombo");
        Instant start = futureStart();

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(AUTH, bearer(stranger)).contentType(JSON)
                        .content(eventJson(venueId, "Sneaky Show", "CONCERT", start, start.plus(3, ChronoUnit.HOURS))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an event that ends before it starts is rejected with 422")
    void createEvent_endBeforeStart_returns422() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        Instant start = futureStart();

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(eventJson(venueId, "Backwards", "CONCERT", start, start.minus(1, ChronoUnit.HOURS))))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("an event starting in the past is rejected with a field error")
    void createEvent_pastStart_returns400() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        Instant past = Instant.now().minus(1, ChronoUnit.DAYS);

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(eventJson(venueId, "Old News", "CONCERT", past, past.plus(3, ChronoUnit.HOURS))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.startTime").exists());
    }

    // ---------- ticket categories ----------

    @Test
    @DisplayName("a price category is tied to a section and reports its capacity")
    void addCategory_returns201() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long sectionId = addSection(token, venueId, "Front", 2, 5);
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/organizer/events/{id}/categories", eventId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"VIP","sectionId":%d,"price":5000.00}""".formatted(sectionId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("VIP"))
                .andExpect(jsonPath("$.price").value(5000.0))
                .andExpect(jsonPath("$.sectionName").value("Front"))
                .andExpect(jsonPath("$.capacity").value(10));
    }

    @Test
    @DisplayName("a section can have only one price category per event")
    void addCategory_sameSectionTwice_returns409() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long sectionId = addSection(token, venueId, "Front", 2, 5);
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());
        addCategory(token, eventId, sectionId, "VIP", "5000.00");

        mockMvc.perform(post("/api/v1/organizer/events/{id}/categories", eventId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"Gold","sectionId":%d,"price":3000.00}""".formatted(sectionId)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a category cannot use a section from a different venue")
    void addCategory_sectionOfOtherVenue_returns422() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueA = createVenue(token, "Hall A", "Colombo");
        long venueB = createVenue(token, "Hall B", "Kandy");
        addSection(token, venueA, "Front", 2, 5);
        long sectionOfB = addSection(token, venueB, "Front", 2, 5);
        long eventAtA = createEvent(token, venueA, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/organizer/events/{id}/categories", eventAtA)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"VIP","sectionId":%d,"price":5000.00}""".formatted(sectionOfB)))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("a negative price is rejected")
    void addCategory_negativePrice_returns400() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long sectionId = addSection(token, venueId, "Front", 2, 5);
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/organizer/events/{id}/categories", eventId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"VIP","sectionId":%d,"price":-1.00}""".formatted(sectionId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.price").exists());
    }

    @Test
    @DisplayName("a category can be repriced and removed while the event is a draft")
    void updateAndDeleteCategory_whileDraft() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long sectionId = addSection(token, venueId, "Front", 2, 5);
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());
        long categoryId = addCategory(token, eventId, sectionId, "VIP", "5000.00");

        mockMvc.perform(put("/api/v1/organizer/events/{id}/categories/{cid}", eventId, categoryId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"VIP Plus","price":7500.50}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("VIP Plus"))
                .andExpect(jsonPath("$.price").value(7500.5));

        mockMvc.perform(delete("/api/v1/organizer/events/{id}/categories/{cid}", eventId, categoryId)
                        .header(AUTH, bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/organizer/events/{id}", eventId).header(AUTH, bearer(token)))
                .andExpect(jsonPath("$.categories", hasSize(0)));
    }

    // ---------- life cycle ----------

    @Test
    @DisplayName("publishing without a category is rejected")
    void publish_withoutCategory_returns422() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/organizer/events/{id}/publish", eventId).header(AUTH, bearer(token)))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("an event with a category can be published")
    void publish_withCategory_becomesPublished() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long eventId = publishedEvent(token, "Rock Night", "CONCERT", "Colombo", futureStart());

        mockMvc.perform(get("/api/v1/organizer/events/{id}", eventId).header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.categories", hasSize(1)));
    }

    @Test
    @DisplayName("a published event is read-only until it is unpublished")
    void update_publishedEvent_isBlocked_untilUnpublished() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long sectionId = addSection(token, venueId, "Main", 2, 5);
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());
        addCategory(token, eventId, sectionId, "Standard", "5000.00");
        publish(token, eventId);

        Instant start = futureStart();
        String body = eventJson(venueId, "Rock Night Renamed", "CONCERT", start, start.plus(3, ChronoUnit.HOURS));

        mockMvc.perform(put("/api/v1/organizer/events/{id}", eventId)
                        .header(AUTH, bearer(token)).contentType(JSON).content(body))
                .andExpect(status().is(422));

        mockMvc.perform(post("/api/v1/organizer/events/{id}/unpublish", eventId).header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mockMvc.perform(put("/api/v1/organizer/events/{id}", eventId)
                        .header(AUTH, bearer(token)).contentType(JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Rock Night Renamed"));
    }

    @Test
    @DisplayName("another organizer cannot see or change my event")
    void otherOrganizer_cannotAccessEvent() throws Exception {
        String owner = tokenFor(Role.ORGANIZER, "owner@example.com");
        String stranger = tokenFor(Role.ORGANIZER, "stranger@example.com");
        long venueId = createVenue(owner, "Grand Hall", "Colombo");
        long eventId = createEvent(owner, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(get("/api/v1/organizer/events/{id}", eventId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/organizer/events/{id}/publish", eventId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an event can be cancelled once")
    void cancel_thenCancelAgain_returns422() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long eventId = createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(token)))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("my event list can be filtered by status")
    void listEvents_filtersByStatus() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Published Show", "CONCERT", "Colombo", futureStart());
        long draftVenue = createVenue(token, "Second Hall", "Kandy");
        createEvent(token, draftVenue, "Draft Show", "SPORTS", futureStart());

        mockMvc.perform(get("/api/v1/organizer/events").header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/v1/organizer/events").param("status", "PUBLISHED").header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Published Show"));
    }
}