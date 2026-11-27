package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.dto.request.CheckInRequest;
import com.evexa.exception.ConflictException;
import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.service.CheckInService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TicketCheckInIT extends AbstractBookingIT {

    @Autowired
    private CheckInService checkInService;

    private String customer;
    private String staff;
    private long eventId;
    private long bookingId;
    private String code;

    @BeforeEach
    void setUpPaidBooking() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        staff = tokenFor(Role.STAFF, "staff@example.com");
        eventId = publishedEventWithSeats(organizer, "Rock Night");
        bookingId = hold(customer, eventId, seatIdsOf(eventId).subList(0, 2));
        payInFull(customer, bookingId);
        code = firstTicketCode(bookingId);
        shiftEvent(eventId, 1, 4); // starts in one hour: check-in is open
    }

    private org.springframework.test.web.servlet.ResultActions checkIn(String token, long event, String ticketCode)
            throws Exception {
        return mockMvc.perform(post("/api/v1/staff/check-in")
                .header(AUTH, bearer(token))
                .contentType(JSON)
                .content("""
                        {"eventId":%d,"code":"%s"}""".formatted(event, ticketCode)));
    }

    // ---------- the customer's tickets ----------

    @Test
    @DisplayName("the customer sees one ticket per seat, with seat details and a 32-character code")
    void tickets_listedForOwner() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/{id}/tickets", bookingId).header(AUTH, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"))
                .andExpect(jsonPath("$[0].eventTitle").value("Rock Night"))
                .andExpect(jsonPath("$[0].sectionName").value("Main"))
                .andExpect(jsonPath("$[0].code").value(matchesPattern("[0-9a-f]{32}")));
    }

    @Test
    @DisplayName("other customers cannot see the tickets or the QR code")
    void tickets_notVisibleToOthers() throws Exception {
        String other = tokenFor(Role.CUSTOMER, "other@example.com");
        long ticketId = db.queryForObject("SELECT id FROM tickets WHERE code = ?", Long.class, code);

        mockMvc.perform(get("/api/v1/bookings/{id}/tickets", bookingId).header(AUTH, bearer(other)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/tickets/{id}/qr", ticketId).header(AUTH, bearer(other)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the QR endpoint returns a PNG image")
    void qr_returnsPng() throws Exception {
        long ticketId = db.queryForObject("SELECT id FROM tickets WHERE code = ?", Long.class, code);

        byte[] bytes = mockMvc.perform(get("/api/v1/tickets/{id}/qr", ticketId).header(AUTH, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(bytes).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');
    }

    // ---------- check-in ----------

    @Test
    @DisplayName("staff can check a ticket in")
    void checkIn_succeeds() throws Exception {
        checkIn(staff, eventId, code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventTitle").value("Rock Night"))
                .andExpect(jsonPath("$.sectionName").value("Main"));

        assertThat(db.queryForObject("SELECT status FROM tickets WHERE code = ?", String.class, code))
                .isEqualTo("USED");
        Long staffId = db.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, "staff@example.com");
        assertThat(db.queryForObject("SELECT checked_in_by FROM tickets WHERE code = ?", Long.class, code))
                .isEqualTo(staffId);
    }

    @Test
    @DisplayName("scanning the same ticket twice is a 409 the second time")
    void checkIn_twice_returns409() throws Exception {
        checkIn(staff, eventId, code).andExpect(status().isOk());

        checkIn(staff, eventId, code)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("already used")));
    }

    @Test
    @DisplayName("a ticket for another event, an unknown code and a cancelled ticket are all refused")
    void checkIn_invalidTickets() throws Exception {
        checkIn(staff, eventId + 999, code).andExpect(status().isUnprocessableEntity());
        checkIn(staff, eventId, "does-not-exist").andExpect(status().isNotFound());

        db.update("UPDATE tickets SET status = 'CANCELLED' WHERE code = ?", code);
        checkIn(staff, eventId, code).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("check-in is refused before it opens and after the event ended")
    void checkIn_outsideTheWindow() throws Exception {
        shiftEvent(eventId, 48, 51);
        checkIn(staff, eventId, code)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("not opened")));

        shiftEvent(eventId, -5, -1);
        checkIn(staff, eventId, code)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("ended")));
    }

    @Test
    @DisplayName("customers cannot check tickets in, and anonymous callers get 401")
    void checkIn_accessRules() throws Exception {
        checkIn(customer, eventId, code).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/staff/check-in").contentType(JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("25 scanners hitting the same ticket at once: exactly one succeeds")
    void checkIn_concurrent_exactlyOneWins() throws Exception {
        List<Long> staffIds = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            staffIds.add(userRepository.save(User.builder()
                    .fullName("Gate " + i)
                    .email("gate" + i + "@example.com")
                    .passwordHash(passwordEncoder.encode(PASSWORD))
                    .role(Role.STAFF)
                    .status(UserStatus.ACTIVE)
                    .build()).getId());
        }
        CheckInRequest request = new CheckInRequest(eventId, code);

        ExecutorService pool = Executors.newFixedThreadPool(staffIds.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (Long staffId : staffIds) {
            Callable<Boolean> task = () -> {
                go.await();
                try {
                    checkInService.checkIn(staffId, request);
                    return true;
                } catch (ConflictException ex) {
                    return false;
                }
            };
            results.add(pool.submit(task));
        }
        go.countDown();

        int winners = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                winners++;
            }
        }
        pool.shutdown();

        assertThat(winners).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM tickets WHERE code = ? AND status = 'USED'", code)).isEqualTo(1);
    }
}