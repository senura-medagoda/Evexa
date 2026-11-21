package com.evexa.controller;

import com.evexa.AbstractIntegrationTest;
import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        userRepository.deleteAll();
    }

    // ---------- helpers ----------

    private static String registerJson(String name, String email, String password, String accountType) {
        return """
                {"fullName":"%s","email":"%s","password":"%s","accountType":"%s"}
                """.formatted(name, email, password, accountType);
    }

    private static String loginJson(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private String register(String name, String email, String password, String accountType) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(name, email, password, accountType)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private User createAdmin(String email, String password) {
        return userRepository.save(User.builder()
                .fullName("Test Admin").email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(Role.ADMIN).status(UserStatus.ACTIVE).build());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- registration ----------

    @Test
    @DisplayName("registering a customer returns 201 and never exposes the password hash")
    void register_customer_returns201() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Nimal Perera", "Nimal@Example.com", "Passw0rd123", "CUSTOMER")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("nimal@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @DisplayName("registering the same email twice returns 409")
    void register_duplicateEmail_returns409() throws Exception {
        register("Nimal", "nimal@example.com", "Passw0rd123", "CUSTOMER");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Other", "NIMAL@example.com", "Passw0rd123", "CUSTOMER")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @ParameterizedTest(name = "weak password [{0}] is rejected")
    @ValueSource(strings = {"short1", "onlyletters", "12345678"})
    @DisplayName("registering with a weak password returns 400 with field errors")
    void register_weakPassword_returns400(String password) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Nimal", "nimal@example.com", password, "CUSTOMER")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---------- login ----------

    @Test
    @DisplayName("login with valid credentials returns a bearer token")
    void login_validCredentials_returnsToken() throws Exception {
        register("Nimal", "nimal@example.com", "Passw0rd123", "CUSTOMER");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("nimal@example.com", "Passw0rd123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("nimal@example.com"));
    }

    @Test
    @DisplayName("login with a wrong password returns 401")
    void login_wrongPassword_returns401() throws Exception {
        register("Nimal", "nimal@example.com", "Passw0rd123", "CUSTOMER");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("nimal@example.com", "WrongPassw0rd")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("an organizer cannot log in until an admin approves the account")
    void login_pendingOrganizer_returns403() throws Exception {
        register("Org One", "org@example.com", "Passw0rd123", "ORGANIZER");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("org@example.com", "Passw0rd123")))
                .andExpect(status().isForbidden());
    }

    // ---------- protected endpoints ----------

    @Test
    @DisplayName("a protected endpoint without a token returns 401")
    void me_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("a garbage token returns 401")
    void me_withGarbageToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer("not-a-real-token")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("a valid token returns the caller's profile")
    void me_withToken_returnsProfile() throws Exception {
        register("Nimal Perera", "nimal@example.com", "Passw0rd123", "CUSTOMER");
        String token = loginAndGetToken("nimal@example.com", "Passw0rd123");

        mockMvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("nimal@example.com"))
                .andExpect(jsonPath("$.fullName").value("Nimal Perera"));
    }

    // ---------- role-based access ----------

    @Test
    @DisplayName("a customer calling an admin endpoint gets 403")
    void adminEndpoint_asCustomer_returns403() throws Exception {
        register("Nimal", "nimal@example.com", "Passw0rd123", "CUSTOMER");
        String token = loginAndGetToken("nimal@example.com", "Passw0rd123");

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("an admin can list users")
    void adminEndpoint_asAdmin_returns200() throws Exception {
        createAdmin("admin@example.com", "Admin@12345");
        String token = loginAndGetToken("admin@example.com", "Admin@12345");

        mockMvc.perform(get("/api/v1/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("an admin approves an organizer, who can then log in")
    void admin_approvesOrganizer_thenOrganizerCanLogin() throws Exception {
        String organizerBody = register("Org One", "org@example.com", "Passw0rd123", "ORGANIZER");
        long organizerId = ((Number) JsonPath.read(organizerBody, "$.id")).longValue();
        createAdmin("admin@example.com", "Admin@12345");
        String adminToken = loginAndGetToken("admin@example.com", "Admin@12345");

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", organizerId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("org@example.com", "Passw0rd123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("an admin cannot change their own status")
    void admin_cannotChangeOwnStatus_returns422() throws Exception {
        User admin = createAdmin("admin@example.com", "Admin@12345");
        String adminToken = loginAndGetToken("admin@example.com", "Admin@12345");

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BLOCKED\"}"))
                .andExpect(status().is(422));
    }
}