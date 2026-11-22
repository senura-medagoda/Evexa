package com.evexa.controller;

import com.evexa.AbstractApiIT;
import com.evexa.model.enums.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.hamcrest.Matchers.hasSize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OrganizerVenueControllerIT extends AbstractApiIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static String venueJson(String name, String city) {
        return """
                {"name":"%s","address":"1 Galle Road","city":"%s"}""".formatted(name, city);
    }

    @Test
    @DisplayName("an organizer creates a venue")
    void createVenue_returns201() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");

        mockMvc.perform(post("/api/v1/organizer/venues")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("Grand Hall", "Colombo")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Grand Hall"))
                .andExpect(jsonPath("$.city").value("Colombo"));
    }

    @Test
    @DisplayName("a second venue with the same name is rejected with 409")
    void createVenue_duplicateName_returns409() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        createVenue(token, "Grand Hall", "Colombo");

        mockMvc.perform(post("/api/v1/organizer/venues")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("grand hall", "Kandy")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a blank venue name is rejected with field errors")
    void createVenue_blankName_returns400() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");

        mockMvc.perform(post("/api/v1/organizer/venues")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("", "Colombo")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    @DisplayName("a customer cannot use organizer endpoints")
    void createVenue_asCustomer_returns403() throws Exception {
        String token = tokenFor(Role.CUSTOMER, "customer@example.com");

        mockMvc.perform(post("/api/v1/organizer/venues")
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("Grand Hall", "Colombo")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("anonymous callers get 401 on organizer endpoints")
    void createVenue_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/organizer/venues")
                        .contentType(JSON).content(venueJson("Grand Hall", "Colombo")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("adding a 3 x 4 section creates 12 seats and a capacity of 12")
    void addSection_generatesSeats() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        addSection(token, venueId, "Front", 3, 4);

        mockMvc.perform(get("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(12))
                .andExpect(jsonPath("$.sections", hasSize(1)))
                .andExpect(jsonPath("$.sections[0].name").value("Front"))
                .andExpect(jsonPath("$.sections[0].rowCount").value(3))
                .andExpect(jsonPath("$.sections[0].seatCount").value(12));

        Integer seatRows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM venue_seats", Integer.class);
        assertThat(seatRows).isEqualTo(12);
    }

    @Test
    @DisplayName("two sections with the same name in one venue are rejected")
    void addSection_duplicateName_returns409() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        addSection(token, venueId, "Front", 2, 2);

        mockMvc.perform(post("/api/v1/organizer/venues/{id}/sections", venueId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"front","rows":2,"seatsPerRow":2}"""))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a section with more than 26 rows is rejected")
    void addSection_tooManyRows_returns400() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");

        mockMvc.perform(post("/api/v1/organizer/venues/{id}/sections", venueId)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content("""
                                {"name":"Huge","rows":27,"seatsPerRow":10}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rows").exists());
    }

    @Test
    @DisplayName("another organizer's venue looks like it does not exist")
    void getVenue_ofAnotherOrganizer_returns404() throws Exception {
        String owner = tokenFor(Role.ORGANIZER, "owner@example.com");
        String stranger = tokenFor(Role.ORGANIZER, "stranger@example.com");
        long venueId = createVenue(owner, "Grand Hall", "Colombo");

        mockMvc.perform(get("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the list contains only the caller's own venues")
    void listVenues_returnsOnlyOwn() throws Exception {
        String org1 = tokenFor(Role.ORGANIZER, "org1@example.com");
        String org2 = tokenFor(Role.ORGANIZER, "org2@example.com");
        createVenue(org1, "Hall A", "Colombo");
        createVenue(org1, "Hall B", "Kandy");
        createVenue(org2, "Hall C", "Galle");

        mockMvc.perform(get("/api/v1/organizer/venues").header(AUTH, bearer(org1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Hall A"));
    }

    @Test
    @DisplayName("a venue can be renamed, but not to a name already in use")
    void updateVenue_changesFields_andRejectsNameClash() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long hallA = createVenue(token, "Hall A", "Colombo");
        createVenue(token, "Hall B", "Kandy");

        mockMvc.perform(put("/api/v1/organizer/venues/{id}", hallA)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("Hall A Renamed", "Negombo")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Hall A Renamed"))
                .andExpect(jsonPath("$.city").value("Negombo"));

        mockMvc.perform(put("/api/v1/organizer/venues/{id}", hallA)
                        .header(AUTH, bearer(token)).contentType(JSON)
                        .content(venueJson("Hall B", "Colombo")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("deleting a venue also removes its sections and seats")
    void deleteVenue_removesSectionsAndSeats() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        addSection(token, venueId, "Front", 2, 5);

        mockMvc.perform(delete("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(token)))
                .andExpect(status().isNotFound());

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM venue_seats", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM venue_sections", Integer.class)).isZero();
    }

    @Test
    @DisplayName("a venue used by an event cannot be deleted")
    void deleteVenue_usedByEvent_returns422() throws Exception {
        String token = tokenFor(Role.ORGANIZER, "org@example.com");
        long venueId = createVenue(token, "Grand Hall", "Colombo");
        createEvent(token, venueId, "Rock Night", "CONCERT", futureStart());

        mockMvc.perform(delete("/api/v1/organizer/venues/{id}", venueId).header(AUTH, bearer(token)))
                .andExpect(status().is(422));
    }
}