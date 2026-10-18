package com.example.financial_api.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(

        @NotBlank @Size(min = 2, max = 100)
        String name) {
}
