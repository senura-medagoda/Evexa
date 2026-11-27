package com.evexa.security;

import com.evexa.model.User;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs after the token's signature and expiry are verified. It then asks the database whether the
 * account is still ACTIVE and what its role is RIGHT NOW. So blocking, deleting or demoting a user
 * works on their very next request, not an hour later when the token expires.
 */
@Component
@RequiredArgsConstructor
public class DatabaseJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        long userId;
        try {
            userId = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException ex) {
            throw new InvalidBearerTokenException("The token subject is not a user id.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidBearerTokenException("The account no longer exists."));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidBearerTokenException("The account is not active.");
        }
        return new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())), jwt.getSubject());
    }
}