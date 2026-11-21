package com.evexa.service;

import com.evexa.dto.request.LoginRequest;
import com.evexa.dto.request.RegisterRequest;
import com.evexa.dto.response.AuthResponse;
import com.evexa.dto.response.UserResponse;
import com.evexa.exception.DuplicateResourceException;
import com.evexa.mapper.UserMapper;
import com.evexa.model.User;
import com.evexa.model.enums.AccountType;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import com.evexa.security.JwtService;
import com.evexa.security.UserPrincipal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AuthService authService;

    private static UserResponse sampleResponse() {
        return new UserResponse(1L, "Nimal Perera", "nimal@example.com",
                Role.CUSTOMER, UserStatus.ACTIVE, Instant.now());
    }

    @ParameterizedTest(name = "{0} account becomes role {1} with status {2}")
    @CsvSource({
            "CUSTOMER,  CUSTOMER,  ACTIVE",
            "ORGANIZER, ORGANIZER, PENDING_APPROVAL"
    })
    @DisplayName("register assigns role and status from the account type")
    void register_assignsRoleAndStatusFromAccountType(AccountType type, Role role, UserStatus status) {
        RegisterRequest request = new RegisterRequest("Nimal Perera", "  Nimal@Example.com ", "Passw0rd123", type);
        when(userRepository.existsByEmail("nimal@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd123")).thenReturn("hashed-pw");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userMapper.toResponse(any(User.class))).thenReturn(sampleResponse());

        authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("nimal@example.com");      // trimmed + lower-cased
        assertThat(saved.getPasswordHash()).isEqualTo("hashed-pw");        // never the raw password
        assertThat(saved.getRole()).isEqualTo(role);
        assertThat(saved.getStatus()).isEqualTo(status);
    }

    @Test
    @DisplayName("register rejects an email that already exists")
    void register_existingEmail_throwsDuplicate() {
        RegisterRequest request = new RegisterRequest("Nimal", "nimal@example.com", "Passw0rd123", AccountType.CUSTOMER);
        when(userRepository.existsByEmail("nimal@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("register translates a database unique-constraint race into a duplicate error")
    void register_constraintViolation_throwsDuplicate() {
        RegisterRequest request = new RegisterRequest("Nimal", "nimal@example.com", "Passw0rd123", AccountType.CUSTOMER);
        when(userRepository.existsByEmail("nimal@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd123")).thenReturn("hashed-pw");
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("login returns a bearer token for valid credentials")
    void login_validCredentials_returnsBearerToken() {
        User user = User.builder().fullName("Nimal Perera").email("nimal@example.com").passwordHash("hash")
                .role(Role.CUSTOMER).status(UserStatus.ACTIVE).build();
        UserPrincipal principal = new UserPrincipal(user);
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);
        when(jwtService.issueToken(user)).thenReturn(new JwtService.IssuedToken("jwt-token", 3600));
        when(userMapper.toResponse(user)).thenReturn(sampleResponse());

        AuthResponse response = authService.login(new LoginRequest("Nimal@Example.com", "Passw0rd123"));

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    @DisplayName("login propagates bad credentials and issues no token")
    void login_badCredentials_issuesNoToken() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("nimal@example.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(jwtService);
    }
}