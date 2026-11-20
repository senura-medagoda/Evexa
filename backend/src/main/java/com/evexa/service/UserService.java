package com.evexa.service;

import com.evexa.dto.response.PageResponse;
import com.evexa.dto.response.UserResponse;
import com.evexa.exception.BusinessRuleException;
import com.evexa.exception.ResourceNotFoundException;
import com.evexa.mapper.UserMapper;
import com.evexa.model.User;
import com.evexa.model.enums.UserStatus;
import com.evexa.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return userMapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(UserStatus status, Pageable pageable) {
        Page<User> page = (status == null)
                ? userRepository.findAll(pageable)
                : userRepository.findByStatus(status, pageable);
        return PageResponse.from(page.map(userMapper::toResponse));
    }

    @Transactional
    public UserResponse updateStatus(Long actingAdminId, Long targetUserId, UserStatus newStatus) {
        if (actingAdminId.equals(targetUserId)) {
            throw new BusinessRuleException("Administrators cannot change their own status.");
        }
        User user = findOrThrow(targetUserId);
        // No save() call needed: the entity is managed inside this transaction,
        // so Hibernate detects the change ("dirty checking") and updates on commit.
        user.setStatus(newStatus);
        return userMapper.toResponse(user);
    }

    private User findOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + id));
    }
}