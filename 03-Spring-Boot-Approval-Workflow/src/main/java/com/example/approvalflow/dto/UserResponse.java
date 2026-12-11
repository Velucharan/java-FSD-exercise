package com.example.approvalflow.dto;

import com.example.approvalflow.enums.Role;
import com.example.approvalflow.model.User;

import java.time.Instant;

public record UserResponse(
        String id,
        String name,
        String email,
        Role role,
        boolean active,
        int activeRequestCount,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getActiveRequestCount(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
