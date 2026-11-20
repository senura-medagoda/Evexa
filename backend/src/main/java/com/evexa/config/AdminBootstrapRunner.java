package com.evexa.config;

import com.evexa.model.User;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import com.evexa.util.EmailUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin account on startup when enabled (dev only).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrapRunner implements ApplicationRunner {

    private final BootstrapAdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            return;
        }
        String email = EmailUtils.normalize(properties.email());
        if (userRepository.existsByEmail(email)) {
            return;
        }
        userRepository.save(User.builder()
                .fullName(properties.fullName())
                .email(email)
                .passwordHash(passwordEncoder.encode(properties.password()))
                .role(Role.ADMIN)
                .status(UserStatus.ACTIVE)
                .build());
        log.info("Bootstrap admin account created: {}", email);
    }
}