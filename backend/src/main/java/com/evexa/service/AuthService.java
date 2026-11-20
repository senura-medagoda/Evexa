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
import com.evexa.util.EmailUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = EmailUtils.normalize(request.email());

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }

        boolean organizer = request.accountType() == AccountType.ORGANIZER;
        User user = User.builder()
                .fullName(request.fullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(organizer ? Role.ORGANIZER : Role.CUSTOMER)
                // Organizers must be approved by an admin before they can log in.
                .status(organizer ? UserStatus.PENDING_APPROVAL : UserStatus.ACTIVE)
                .build();

        try {
            // saveAndFlush hits the database immediately, so a unique-constraint
            // violation from a concurrent registration surfaces here.
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with this email already exists.");
        }
        return userMapper.toResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        EmailUtils.normalize(request.email()), request.password()));

        User user = ((UserPrincipal) authentication.getPrincipal()).getUser();
        JwtService.IssuedToken token = jwtService.issueToken(user);

        return new AuthResponse(token.value(), "Bearer", token.expiresInSeconds(),
                userMapper.toResponse(user));
    }
}