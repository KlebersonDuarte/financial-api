package com.example.financial_api.user.dto;

import java.time.Instant;

import com.example.financial_api.user.Role;
import com.example.financial_api.user.User;

public record UserResponse(Long id, String name, String email, Role role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
