package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingFlowIT extends AbstractBookingIT {

    private String organizer;
    private String customer;
    private long eventId;
    private List<Long> seats;

    @BeforeEach
    void setUpEvent() throws Exception {
        organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        seats = seatIdsOf(eventId);
    }

    // ---------- holding seats ----------

    @Test
    @DisplayName("holding two seats creates a pending booking with the right total")
    void hold_createsPendingBooking() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customer)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(0, 2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(10000.0))
                .andExpect(jsonPath("$.currency").value("LKR"))
                .andExpect(jsonPath("$.eventTitle").value("Rock Night"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());

        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'HELD'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'AVAILABLE'")).isEqualTo(8);
    }

    @Test
    @DisplayName("the public seat map shows held seats to everyone")
    void seatMap_showsHeldSeats() throws Exception {
        hold(customer, eventId, seats.subList(0, 2));

        mockMvc.perform(get("/api/v1/events/{id}/seats", eventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)))
                .andExpect(jsonPath("$[?(@.status == 'HELD')]", hasSize(2)))
                .andExpect(jsonPath("$[?(@.status == 'AVAILABLE')]", hasSize(8)));
    }

    @Test
    @DisplayName("a seat that is already held cannot be held again, and the response names it")
    void hold_alreadyHeld_returns409() throws Exception {
        hold(customer, eventId, seats.subList(0, 2));
        String other = tokenFor(Role.CUSTOMER, "other@example.com");

        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(other)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(1, 3))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.unavailableSeatIds", hasSize(1)));

        // The failed attempt must not have changed anything.
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'HELD'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM bookings")).isEqualTo(1);
    }

    @Test
    @DisplayName("more than six seats in one booking is rejected")
    void hold_moreThanLimit_returns422() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customer)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(0, 7))))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("a customer cannot have more than three unpaid bookings")
    void hold_tooManyOpenBookings_returns422() throws Exception {
        hold(customer, eventId, seats.subList(0, 1));
        hold(customer, eventId, seats.subList(1, 2));
        hold(customer, eventId, seats.subList(2, 3));

        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customer)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(3, 4))))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("a draft event cannot be booked")
    void hold_onDraftEvent_returns404() throws Exception {
        long venueId = createVenue(organizer, "Draft Hall", "Kandy");
        long draftId = createEvent(organizer, venueId, "Draft Show", "CONCERT", futureStart());

        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customer)).contentType(JSON)
                        .content(holdJson(draftId, List.of(1L))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an organizer cannot book seats")
    void hold_asOrganizer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(organizer)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(0, 1))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("anonymous callers cannot book seats")
    void hold_withoutToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(JSON).content(holdJson(eventId, seats.subList(0, 1))))
                .andExpect(status().isUnauthorized());
    }

    // ---------- looking at bookings ----------

    @Test
    @DisplayName("a customer sees their own booking, but not someone else's")
    void getBooking_ownerOnly() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));
        String stranger = tokenFor(Role.CUSTOMER, "stranger@example.com");

        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));
        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the booking list contains only my bookings and can be filtered by status")
    void listBookings_returnsOwnBookings() throws Exception {
        hold(customer, eventId, seats.subList(0, 1));
        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        hold(other, eventId, seats.subList(1, 2));

        mockMvc.perform(get("/api/v1/bookings").header(AUTH, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].eventTitle").value("Rock Night"));
        mockMvc.perform(get("/api/v1/bookings").param("status", "CONFIRMED").header(AUTH, bearer(customer)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ---------- paying ----------

    @Test
    @DisplayName("a successful payment confirms the booking and sells the seats")
    void pay_success_confirmsBookingAndSellsSeats() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        pay(customer, bookingId, "key-0001", "tok_success")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedAt").isNotEmpty());

        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'SOLD'")).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM payments WHERE status = 'SUCCEEDED'")).isEqualTo(1);
        mockMvc.perform(get("/api/v1/events/{id}/seats", eventId))
                .andExpect(jsonPath("$[?(@.status == 'SOLD')]", hasSize(2)));

        // Sold seats can never be held by anyone else.
        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(other)).contentType(JSON)
                        .content(holdJson(eventId, seats.subList(0, 1))))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("a declined payment keeps the booking pending and a retry can succeed")
    void pay_declined_keepsBookingPending_thenRetrySucceeds() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        pay(customer, bookingId, "key-0001", "tok_declined")
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.detail").value(containsString("declined")));
        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(jsonPath("$.status").value("PENDING"));

        pay(customer, bookingId, "key-0002", "tok_success")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertThat(count("SELECT COUNT(*) FROM payments WHERE status = 'FAILED'")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM payments WHERE status = 'SUCCEEDED'")).isEqualTo(1);
    }

    @Test
    @DisplayName("repeating a payment with the same idempotency key charges only once")
    void pay_sameIdempotencyKey_chargesOnce() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        pay(customer, bookingId, "key-0001", "tok_success").andExpect(status().isOk());
        pay(customer, bookingId, "key-0001", "tok_success")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        assertThat(count("SELECT COUNT(*) FROM payments")).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'SOLD'")).isEqualTo(2);
    }

    @Test
    @DisplayName("repeating a declined payment with the same key returns the same failure without a new attempt")
    void pay_declinedKeyReplay_returnsSameFailure() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));

        pay(customer, bookingId, "key-0001", "tok_declined").andExpect(status().is(402));
        pay(customer, bookingId, "key-0001", "tok_success").andExpect(status().is(402));

        assertThat(count("SELECT COUNT(*) FROM payments")).isEqualTo(1);
    }

    @Test
    @DisplayName("a payment provider outage fails the attempt but keeps the booking")
    void pay_providerOutage_returns402() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));

        pay(customer, bookingId, "key-0001", "tok_outage")
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.detail").value(containsString("unavailable")));

        assertThat(count("SELECT COUNT(*) FROM payments WHERE status = 'FAILED'")).isEqualTo(1);
        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("paying without an Idempotency-Key header is rejected")
    void pay_withoutIdempotencyKey_returns400() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));

        mockMvc.perform(post("/api/v1/bookings/{id}/pay", bookingId)
                        .header(AUTH, bearer(customer)).contentType(JSON)
                        .content("""
                                {"paymentToken":"tok_success"}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a booking that is already paid cannot be paid again with a new key")
    void pay_alreadyPaid_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        pay(customer, bookingId, "key-0001", "tok_success").andExpect(status().isOk());

        pay(customer, bookingId, "key-0002", "tok_success").andExpect(status().is(422));
    }

    @Test
    @DisplayName("someone else's booking cannot be paid")
    void pay_someoneElsesBooking_returns404() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        String stranger = tokenFor(Role.CUSTOMER, "stranger@example.com");

        pay(stranger, bookingId, "key-0001", "tok_success").andExpect(status().isNotFound());
    }

    // ---------- releasing ----------

    @Test
    @DisplayName("releasing a hold frees the seats for other customers")
    void releaseHold_freesSeats() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 2));

        mockMvc.perform(delete("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(count("SELECT COUNT(*) FROM event_seats WHERE status = 'AVAILABLE'")).isEqualTo(10);

        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        hold(other, eventId, seats.subList(0, 2));
    }

    @Test
    @DisplayName("a confirmed booking cannot be released")
    void releaseHold_confirmedBooking_returns422() throws Exception {
        long bookingId = hold(customer, eventId, seats.subList(0, 1));
        pay(customer, bookingId, "key-0001", "tok_success").andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/bookings/{id}", bookingId).header(AUTH, bearer(customer)))
                .andExpect(status().is(422));
    }

    // ---------- organizer rules ----------

    @Test
    @DisplayName("an organizer cannot unpublish or cancel an event that has bookings")
    void organizer_cannotUnpublishOrCancel_whileBookingsExist() throws Exception {
        hold(customer, eventId, seats.subList(0, 1));

        mockMvc.perform(post("/api/v1/organizer/events/{id}/unpublish", eventId).header(AUTH, bearer(organizer)))
                .andExpect(status().is(422));
        mockMvc.perform(post("/api/v1/organizer/events/{id}/cancel", eventId).header(AUTH, bearer(organizer)))
                .andExpect(status().is(422));
    }

    @Test
    @DisplayName("the seat map of a draft event is not public")
    void seatMap_ofDraftEvent_returns404() throws Exception {
        long venueId = createVenue(organizer, "Draft Hall", "Kandy");
        long draftId = createEvent(organizer, venueId, "Draft Show", "CONCERT", futureStart());

        mockMvc.perform(get("/api/v1/events/{id}/seats", draftId))
                .andExpect(status().isNotFound());
    }
}