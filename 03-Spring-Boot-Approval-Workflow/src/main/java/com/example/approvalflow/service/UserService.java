package com.example.approvalflow.service;

import com.example.approvalflow.dto.CreateUserRequest;
import com.example.approvalflow.dto.UserResponse;
import com.example.approvalflow.enums.Role;
import com.example.approvalflow.exception.DuplicateResourceException;
import com.example.approvalflow.exception.ResourceNotFoundException;
import com.example.approvalflow.model.User;
import com.example.approvalflow.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse createUser(CreateUserRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("User already exists with email: " + normalizedEmail);
        }

        Instant now = Instant.now();
        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(hashPassword(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        user.setActiveRequestCount(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setVersion(1);

        return UserResponse.from(userRepository.save(user));
    }

    public List<UserResponse> getAllUsers(Role role, Boolean active) {
        List<User> users;
        if (role != null && Boolean.TRUE.equals(active)) {
            users = userRepository.findByRoleAndActiveTrue(role);
        } else if (role != null) {
            users = userRepository.findByRole(role);
        } else if (Boolean.TRUE.equals(active)) {
            users = userRepository.findByActiveTrueOrderByNameAsc();
        } else if (Boolean.FALSE.equals(active)) {
            users = userRepository.findByActiveFalse();
        } else {
            users = userRepository.findAll();
        }
        return users.stream().map(UserResponse::from).toList();
    }

    public UserResponse getUserById(String id) {
        return UserResponse.from(findEntityById(id));
    }

    public List<UserResponse> searchByName(String name) {
        return userRepository.findByNameContainingIgnoreCase(name).stream()
                .map(UserResponse::from)
                .toList();
    }

    public UserResponse updateActiveStatus(String id, boolean active) {
        User user = findEntityById(id);
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        user.setVersion(user.getVersion() + 1);
        return UserResponse.from(userRepository.save(user));
    }

    public User findEntityById(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private String hashPassword(String rawPassword) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            return "sha256:" + HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
