package com.example.financial_api.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// A DTO (data transfer object) is the shape of what comes in or goes out of the API.
// It is separate from the entity so the API never exposes (or accepts) fields by accident,
// such as the password hash or the role.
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
