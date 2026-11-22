package com.evexa.controller;

import com.evexa.AbstractApiIT;
import com.evexa.model.enums.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicEventControllerIT extends AbstractApiIT {

    private static Instant inDays(long days) {
        return Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    @Test
    @DisplayName("draft events are invisible to the public")
    void draftEvents_areNotPublic() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        long draftId = createEvent(token, venueId, "Secret Show", "CONCERT", inDays(10));

        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/events/{id}", draftId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a published event is visible without logging in, with venue and prices")
    void publishedEvent_isVisibleToAnonymousUsers() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long eventId = publishedEvent(token, "Rock Night", "CONCERT", "Colombo", inDays(10));

        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Rock Night"))
                .andExpect(jsonPath("$.content[0].city").value("Colombo"));

        mockMvc.perform(get("/api/v1/events/{id}", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Rock Night"))
                .andExpect(jsonPath("$.venue.city").value("Colombo"))
                .andExpect(jsonPath("$.organizerName").isNotEmpty())
                .andExpect(jsonPath("$.categories", hasSize(1)))
                .andExpect(jsonPath("$.categories[0].name").value("Standard"))
                .andExpect(jsonPath("$.categories[0].capacity").value(10));
    }

    @Test
    @DisplayName("search by title is case-insensitive")
    void search_byTitle() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Rock Night", "CONCERT", "Colombo", inDays(10));
        publishedEvent(token, "Jazz Evening", "CONCERT", "Colombo", inDays(11));

        mockMvc.perform(get("/api/v1/events").param("q", "ROCK"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Rock Night"));
    }

    @Test
    @DisplayName("search combines category and city filters; the city match ignores case")
    void search_byCategoryAndCity() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Rock Night", "CONCERT", "Colombo", inDays(10));
        publishedEvent(token, "Derby Day", "SPORTS", "Kandy", inDays(11));
        publishedEvent(token, "Jazz Evening", "CONCERT", "Kandy", inDays(12));

        mockMvc.perform(get("/api/v1/events").param("category", "CONCERT").param("city", "kandy"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Jazz Evening"));
    }

    @Test
    @DisplayName("search by date range keeps only events inside the range")
    void search_byDateRange() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Soon Show", "CONCERT", "Colombo", inDays(10));
        publishedEvent(token, "Later Show", "CONCERT", "Kandy", inDays(40));

        mockMvc.perform(get("/api/v1/events").param("from", inDays(20).toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Later Show"));
        mockMvc.perform(get("/api/v1/events").param("to", inDays(20).toString()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Soon Show"));
    }

    @Test
    @DisplayName("% and _ in the search text are literal characters, not wildcards")
    void search_treatsWildcardsLiterally() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Rock Night", "CONCERT", "Colombo", inDays(10));

        mockMvc.perform(get("/api/v1/events").param("q", "%"))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/events").param("q", "_ock"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("cancelled events disappear from public search and detail")
    void cancelledEvents_areHidden() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long eventId = publishedEvent(token, "Rock Night", "CONCERT", "Colombo", inDays(10));

        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(token)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/events"))
                .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/v1/events/{id}", eventId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("sorting by a property outside the whitelist is rejected")
    void search_rejectsUnsafeSort() throws Exception {
        mockMvc.perform(get("/api/v1/events").param("sort", "organizer.passwordHash,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("results can be sorted by title descending")
    void search_sortsByTitleDescending() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Alpha Night", "CONCERT", "Colombo", inDays(10));
        publishedEvent(token, "Beta Night", "CONCERT", "Colombo", inDays(11));

        mockMvc.perform(get("/api/v1/events").param("sort", "title,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Beta Night"))
                .andExpect(jsonPath("$.content[1].title").value("Alpha Night"));
    }

    @Test
    @DisplayName("results are paged")
    void search_paginates() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEvent(token, "Show One", "CONCERT", "Colombo", inDays(10));
        publishedEvent(token, "Show Two", "CONCERT", "Colombo", inDays(11));
        publishedEvent(token, "Show Three", "CONCERT", "Colombo", inDays(12));

        mockMvc.perform(get("/api/v1/events").param("size", "2"))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(get("/api/v1/events").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }
}