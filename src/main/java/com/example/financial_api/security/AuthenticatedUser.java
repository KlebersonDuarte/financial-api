package com.example.financial_api.security;

import com.example.financial_api.user.Role;

// Who is making the request. Built from the JWT, so no database call is needed per request.
public record AuthenticatedUser(Long id, String email, Role role) {
}
