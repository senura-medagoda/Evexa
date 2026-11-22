package com.evexa.security;

import org.springframework.security.oauth2.jwt.Jwt;

/** Small helper so controllers read the caller's id the same way everywhere. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}