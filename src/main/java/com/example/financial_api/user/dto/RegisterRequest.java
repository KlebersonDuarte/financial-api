package com.example.financial_api.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank @Size(min = 2, max = 100)
        String name,

        @NotBlank @Email @Size(max = 255)
        String email,

        @NotBlank
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,64}$",
                message = "must have 8 to 64 characters, with a lowercase letter, an uppercase letter and a number")
        String password) {
}
