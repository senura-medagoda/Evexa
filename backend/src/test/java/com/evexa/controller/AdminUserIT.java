package com.evexa.controller;

import com.evexa.AbstractBookingIT;
import com.evexa.model.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserIT extends AbstractBookingIT {

    private String admin;

    @BeforeEach
    void setUpAdmin() throws Exception {
        admin = tokenFor(Role.ADMIN, "admin@example.com");
    }

    // ---------- helpers ----------

    private ResultActions createUser(String token, String fullName, String email, String role) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/users")
                .header(AUTH, bearer(token))
                .contentType(JSON)
                .content("""
                        {"fullName":"%s","email":"%s","password":"%s","role":"%s"}"""
                        .formatted(fullName, email, PASSWORD, role)));
    }

    private ResultActions updateUser(String token, long userId, String fullName, String email, String role,
                                     String passwordJson) throws Exception {
        return mockMvc.perform(put("/api/v1/admin/users/{id}", userId)
                .header(AUTH, bearer(token))
                .contentType(JSON)
                .content("""
                        {"fullName":"%s","email":"%s","role":"%s"%s}"""
                        .formatted(fullName, email, role, passwordJson)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(JSON)
                .content("""
                        {"email":"%s","password":"%s"}""".formatted(email, password)));
    }

    private long userId(String email) {
        Long id = db.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
        return id == null ? -1L : id;
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/users/me").header(AUTH, bearer(token)));
    }

    private ResultActions setStatus(long userId, String status) throws Exception {
        return mockMvc.perform(patch("/api/v1/admin/users/{id}/status", userId)
                .header(AUTH, bearer(admin))
                .contentType(JSON)
                .content("""
                        {"status":"%s"}""".formatted(status)));
    }

    private ResultActions deleteUser(long userId) throws Exception {
        return mockMvc.perform(delete("/api/v1/admin/users/{id}", userId).header(AUTH, bearer(admin)));
    }

    // ---------- create ----------

    @Test
    @DisplayName("an admin can create a staff member who can then log in")
    void create_staff_canLogIn() throws Exception {
        createUser(admin, "Gate Staff", "Staff@Example.com", "STAFF")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("staff@example.com"))
                .andExpect(jsonPath("$.role").value("STAFF"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        login("staff@example.com", PASSWORD).andExpect(status().isOk());
    }

    @Test
    @DisplayName("duplicate emails (any letter case), weak passwords and unknown roles are rejected")
    void create_validation() throws Exception {
        createUser(admin, "One", "dup@example.com", "STAFF").andExpect(status().isCreated());

        createUser(admin, "Two", "DUP@example.com", "STAFF").andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/admin/users")
                        .header(AUTH, bearer(admin))
                        .contentType(JSON)
                        .content("""
                                {"fullName":"Weak","email":"weak@example.com","password":"short","role":"STAFF"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());

        createUser(admin, "Odd", "odd@example.com", "SUPERHERO").andExpect(status().isBadRequest());

        assertThat(count("SELECT COUNT(*) FROM users WHERE email IN ('weak@example.com','odd@example.com')"))
                .isZero();
    }

    @Test
    @DisplayName("only admins can use the user-management endpoints")
    void nonAdmin_isForbidden() throws Exception {
        String customer = tokenFor(Role.CUSTOMER, "buyer@example.com");

        createUser(customer, "X", "x@example.com", "STAFF").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users").header(AUTH, bearer(customer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- read ----------

    @Test
    @DisplayName("an admin can fetch one user, and an unknown id is 404")
    void get_oneUser() throws Exception {
        createUser(admin, "Gate Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());
        long id = userId("staff@example.com");

        mockMvc.perform(get("/api/v1/admin/users/{id}", id).header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("staff@example.com"));

        mockMvc.perform(get("/api/v1/admin/users/{id}", 999999).header(AUTH, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the list can be filtered by role and searched by text; unsafe sort fields are rejected")
    void list_filtersAndSort() throws Exception {
        createUser(admin, "Gate Alpha", "alpha@example.com", "STAFF").andExpect(status().isCreated());
        createUser(admin, "Gate Beta", "beta@example.com", "STAFF").andExpect(status().isCreated());
        createUser(admin, "Carol Customer", "carol@example.com", "CUSTOMER").andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/admin/users").param("role", "STAFF").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/admin/users")
                        .param("role", "STAFF").param("q", "alpha").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("alpha@example.com"));

        mockMvc.perform(get("/api/v1/admin/users").param("sort", "passwordHash,asc").header(AUTH, bearer(admin)))
                .andExpect(status().isBadRequest());
    }

    // ---------- update ----------

    @Test
    @DisplayName("an admin can change name, email and role; the email is normalised")
    void update_nameEmailRole() throws Exception {
        createUser(admin, "Gate Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());
        long id = userId("staff@example.com");

        updateUser(admin, id, "Renamed Person", "New.Email@Example.com", "CUSTOMER", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed Person"))
                .andExpect(jsonPath("$.email").value("new.email@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        login("new.email@example.com", PASSWORD).andExpect(status().isOk());
        login("staff@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("setting a new password makes the new one work and the old one stop working")
    void update_password() throws Exception {
        createUser(admin, "Gate Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());
        long id = userId("staff@example.com");

        updateUser(admin, id, "Gate Staff", "staff@example.com", "STAFF", ",\"password\":\"NewPassw0rd1\"")
                .andExpect(status().isOk());

        login("staff@example.com", "NewPassw0rd1").andExpect(status().isOk());
        login("staff@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("changing an email to one that is taken is a 409")
    void update_duplicateEmail() throws Exception {
        createUser(admin, "One", "one@example.com", "STAFF").andExpect(status().isCreated());
        createUser(admin, "Two", "two@example.com", "STAFF").andExpect(status().isCreated());

        updateUser(admin, userId("two@example.com"), "Two", "ONE@example.com", "STAFF", "")
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("an admin cannot change their own role, but can change their own name")
    void update_self() throws Exception {
        long adminId = userId("admin@example.com");

        updateUser(admin, adminId, "Admin", "admin@example.com", "STAFF", "")
                .andExpect(status().isUnprocessableEntity());
        assertThat(db.queryForObject("SELECT role FROM users WHERE id = ?", String.class, adminId))
                .isEqualTo("ADMIN");

        updateUser(admin, adminId, "Renamed Admin", "admin@example.com", "ADMIN", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Renamed Admin"));
    }

    @Test
    @DisplayName("an organizer who owns events cannot be demoted")
    void update_organizerWithEvents_roleLocked() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEventWithSeats(organizer, "Rock Night");

        updateUser(admin, userId("org@example.com"), "Organizer", "org@example.com", "CUSTOMER", "")
                .andExpect(status().isUnprocessableEntity());

        assertThat(db.queryForObject("SELECT role FROM users WHERE email = 'org@example.com'", String.class))
                .isEqualTo("ORGANIZER");
    }

    @Test
    @DisplayName("a customer who has bookings cannot change role")
    void update_customerWithBookings_roleLocked() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        String customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        long eventId = publishedEventWithSeats(organizer, "Rock Night");
        hold(customer, eventId, seatIdsOf(eventId).subList(0, 1));

        updateUser(admin, userId("buyer@example.com"), "Buyer", "buyer@example.com", "STAFF", "")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("a role change takes effect on the user's very next request, with the same token")
    void roleChange_isImmediate() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        String customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        long eventId = publishedEventWithSeats(organizer, "Rock Night");
        String holdBody = holdJson(eventId, seatIdsOf(eventId).subList(0, 1));

        updateUser(admin, userId("buyer@example.com"), "Buyer", "buyer@example.com", "STAFF", "")
                .andExpect(status().isOk());

        // same token, but the database now says STAFF, so the customer-only endpoint refuses it
        mockMvc.perform(post("/api/v1/bookings")
                        .header(AUTH, bearer(customer))
                        .contentType(JSON)
                        .content(holdBody))
                .andExpect(status().isForbidden());

        assertThat(count("SELECT COUNT(*) FROM bookings")).isZero();
    }

    // ---------- status ----------

    @Test
    @DisplayName("blocking revokes the user's token at once, and unblocking restores it")
    void block_and_unblock_areImmediate() throws Exception {
        String staff = tokenFor(Role.STAFF, "staff@example.com");
        long id = userId("staff@example.com");
        me(staff).andExpect(status().isOk());

        setStatus(id, "BLOCKED").andExpect(status().isOk());
        me(staff).andExpect(status().isUnauthorized());
        login("staff@example.com", PASSWORD).andExpect(status().isForbidden());

        setStatus(id, "ACTIVE").andExpect(status().isOk());
        me(staff).andExpect(status().isOk());
    }

    @Test
    @DisplayName("DELETED cannot be set through the status endpoint")
    void status_cannotBeSetToDeleted() throws Exception {
        createUser(admin, "Gate Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());

        setStatus(userId("staff@example.com"), "DELETED").andExpect(status().isUnprocessableEntity());
    }

    // ---------- delete ----------

    @Test
    @DisplayName("deleting a user anonymises the row, blocks login and old tokens, and frees the email")
    void delete_anonymises() throws Exception {
        String staff = tokenFor(Role.STAFF, "staff@example.com");
        long id = userId("staff@example.com");

        deleteUser(id).andExpect(status().isNoContent());

        assertThat(db.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
                .isEqualTo("DELETED");
        assertThat(db.queryForObject("SELECT email FROM users WHERE id = ?", String.class, id))
                .isEqualTo("deleted-" + id + "@deleted.invalid");
        assertThat(db.queryForObject("SELECT full_name FROM users WHERE id = ?", String.class, id))
                .isEqualTo("Deleted user");

        login("staff@example.com", PASSWORD).andExpect(status().isUnauthorized());
        me(staff).andExpect(status().isUnauthorized());

        // hidden from the default list, visible when asked for explicitly
        mockMvc.perform(get("/api/v1/admin/users").param("size", "100").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == %d)]", id).isEmpty());
        mockMvc.perform(get("/api/v1/admin/users").param("status", "DELETED").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        // the address can be used again for a brand new account
        createUser(admin, "Second Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("deleting the same user twice is a 404 the second time")
    void delete_twice() throws Exception {
        createUser(admin, "Gate Staff", "staff@example.com", "STAFF").andExpect(status().isCreated());
        long id = userId("staff@example.com");

        deleteUser(id).andExpect(status().isNoContent());
        deleteUser(id).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("an admin cannot delete themselves")
    void delete_self() throws Exception {
        deleteUser(userId("admin@example.com")).andExpect(status().isUnprocessableEntity());

        assertThat(db.queryForObject("SELECT status FROM users WHERE email = 'admin@example.com'", String.class))
                .isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("a customer with an open booking cannot be deleted")
    void delete_customerWithOpenBooking() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        String customer = tokenFor(Role.CUSTOMER, "buyer@example.com");
        long eventId = publishedEventWithSeats(organizer, "Rock Night");
        hold(customer, eventId, seatIdsOf(eventId).subList(0, 1));

        deleteUser(userId("buyer@example.com")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("an organizer with a published event cannot be deleted")
    void delete_organizerWithPublishedEvent() throws Exception {
        String organizer = tokenFor(Role.ORGANIZER, "org@example.com");
        publishedEventWithSeats(organizer, "Rock Night");

        deleteUser(userId("org@example.com")).andExpect(status().isUnprocessableEntity());
    }
}