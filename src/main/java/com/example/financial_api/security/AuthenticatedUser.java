package com.example.financial_api.security;

import com.example.financial_api.user.Role;

public record AuthenticatedUser(Long id, String email, Role role) {
}
