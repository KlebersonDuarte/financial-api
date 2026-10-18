package com.example.financial_api.user.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
