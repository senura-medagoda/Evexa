package com.evexa.security;

import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-with-at-least-32-chars";
    private static final String OTHER_SECRET = "a-completely-different-secret-of-32-plus-chars";
    private static final String ISSUER = "evexa-test";

    private final JwtConfig jwtConfig = new JwtConfig();

    private JwtService serviceWith(String secret, Duration ttl) {
        JwtProperties properties = new JwtProperties(secret, ISSUER, ttl);
        return new JwtService(jwtConfig.jwtEncoder(properties), properties);
    }

    private JwtDecoder decoderWith(String secret, String issuer) {
        return jwtConfig.jwtDecoder(new JwtProperties(secret, issuer, Duration.ofMinutes(30)));
    }

    private User sampleUser() {
        User user = User.builder().fullName("Nimal").email("nimal@example.com").passwordHash("hash")
                .role(Role.ORGANIZER).status(UserStatus.ACTIVE).build();
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }

    @Test
    @DisplayName("issued token carries subject, issuer, email and roles")
    void issueToken_containsExpectedClaims() {
        JwtService.IssuedToken token = serviceWith(SECRET, Duration.ofMinutes(30)).issueToken(sampleUser());

        Jwt jwt = decoderWith(SECRET, ISSUER).decode(token.value());

        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo(ISSUER);
        assertThat(jwt.getClaimAsString("email")).isEqualTo("nimal@example.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ORGANIZER");
        assertThat(token.expiresInSeconds()).isEqualTo(1800);
    }

    @Test
    @DisplayName("a token signed with another secret is rejected")
    void decode_wrongSecret_isRejected() {
        JwtService.IssuedToken token = serviceWith(SECRET, Duration.ofMinutes(30)).issueToken(sampleUser());

        assertThatThrownBy(() -> decoderWith(OTHER_SECRET, ISSUER).decode(token.value()))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("an expired token is rejected")
    void decode_expiredToken_isRejected() {
        JwtProperties properties = new JwtProperties(SECRET, ISSUER, Duration.ofMinutes(30));
        JwtEncoder encoder = jwtConfig.jwtEncoder(properties);

        // A token that was valid for 30 minutes but was issued 2 hours ago.
        Instant issuedAt = Instant.now().minus(Duration.ofHours(2));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject("42")
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(Duration.ofMinutes(30)))
                .build();
        String expiredToken = encoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        assertThatThrownBy(() -> decoderWith(SECRET, ISSUER).decode(expiredToken))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("a token from a different issuer is rejected")
    void decode_wrongIssuer_isRejected() {
        JwtService.IssuedToken token = serviceWith(SECRET, Duration.ofMinutes(30)).issueToken(sampleUser());

        assertThatThrownBy(() -> decoderWith(SECRET, "someone-else").decode(token.value()))
                .isInstanceOf(BadJwtException.class);
    }
}