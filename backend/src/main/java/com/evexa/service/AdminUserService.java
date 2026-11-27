package com.evexa.service;

import com.evexa.dto.request.CreateUserRequest;
import com.evexa.dto.request.UpdateUserRequest;
import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.UserResponse;
import com.evexa.exception.BadRequestException;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.DuplicateResourceException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.UserMapper;
import com.evexa.model.User;
import com.evexa.model.enums.BookingStatus;
import com.evexa.model.enums.EventStatus;
import com.evexa.model.enums.Role;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.BookingRepository;
import com.evexa.repository.EventRepository;
import com.evexa.repository.UserRepository;
import com.evexa.repository.UserSpecifications;
import com.evexa.repository.VenueRepository;
import com.evexa.util.PageableUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Everything an administrator can do to user accounts. The safety rules live here:
 * no self-harm (own role/status/delete), no orphaning of data, and no resurrecting deleted accounts.
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final Set<String> SORTABLE = Set.of("createdAt", "fullName", "email");
    private static final List<BookingStatus> OPEN_BOOKINGS = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    private final UserRepository userRepository;
    private final EventRepository eventRepository;
    private final VenueRepository venueRepository;
    private final BookingRepository bookingRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(UserStatus status, Role role, String q, Pageable pageable) {
        PageableUtils.requireSortableBy(pageable, SORTABLE);
        Page<User> page = userRepository.findAll(UserSpecifications.matching(status, role, q), pageable);
        return PageResponse.from(page.map(userMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return userMapper.toResponse(find(id));
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        UserStatus status = request.status() == null ? UserStatus.ACTIVE : request.status();
        if (status == UserStatus.DELETED) {
            throw new BadRequestException("A user cannot be created in the DELETED status.");
        }
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }
        User user = User.builder()
                .fullName(request.fullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(request.role())
                .status(status)
                .build();
        try {
            return userMapper.toResponse(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }
    }

    @Transactional
    public UserResponse update(Long actingAdminId, Long id, UpdateUserRequest request) {
        User user = findActive(id);

        String email = normalize(request.email());
        if (!email.equals(user.getEmail()) && userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }
        if (request.role() != user.getRole()) {
            changeRole(actingAdminId, user, request.role());
        }
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        try {
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("A user with this email already exists.");
        }
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateStatus(Long actingAdminId, Long id, UserStatus newStatus) {
        User user = findActive(id);
        if (user.getId().equals(actingAdminId)) {
            throw new BusinessRuleException("You cannot change your own account status.");
        }
        if (newStatus == UserStatus.DELETED) {
            throw new BusinessRuleException("Use DELETE /api/v1/admin/users/{id} to delete a user.");
        }
        user.setStatus(newStatus);
        return userMapper.toResponse(user);
    }

    /**
     * Soft delete + anonymize. Bookings, payments and events keep pointing at this row (financial records must
     * survive), but the personal data is scrubbed and the account can never sign in again.
     */
    @Transactional
    public void delete(Long actingAdminId, Long id) {
        User user = findActive(id);
        if (user.getId().equals(actingAdminId)) {
            throw new BusinessRuleException("You cannot delete your own account.");
        }
        if (bookingRepository.existsByCustomerIdAndStatusIn(id, OPEN_BOOKINGS)) {
            throw new BusinessRuleException(
                    "This user has unpaid or paid bookings. Cancel them first, or block the account instead.");
        }
        if (eventRepository.existsByOrganizerIdAndStatus(id, EventStatus.PUBLISHED)) {
            throw new BusinessRuleException(
                    "This organizer has published events. Cancel or unpublish them first, or block the account instead.");
        }
        user.setStatus(UserStatus.DELETED);
        user.setFullName("Deleted user");
        user.setEmail("deleted-" + id + "@deleted.invalid");
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
    }

    private void changeRole(Long actingAdminId, User user, Role newRole) {
        if (user.getId().equals(actingAdminId)) {
            throw new BusinessRuleException("You cannot change your own role.");
        }
        if (user.getRole() == Role.ORGANIZER
                && (eventRepository.existsByOrganizerId(user.getId())
                || venueRepository.existsByOrganizerId(user.getId()))) {
            throw new BusinessRuleException("This organizer owns venues or events, so the role cannot change.");
        }
        if (user.getRole() == Role.CUSTOMER && bookingRepository.existsByCustomerId(user.getId())) {
            throw new BusinessRuleException("This customer has bookings, so the role cannot change.");
        }
        user.setRole(newRole);
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + id));
    }

    /** A deleted account is final: it is treated as missing for every change. */
    private User findActive(Long id) {
        User user = find(id);
        if (user.getStatus() == UserStatus.DELETED) {
            throw new ResourceNotFoundException("User not found with id " + id);
        }
        return user;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}