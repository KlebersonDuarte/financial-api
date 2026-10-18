package com.example.financial_api.investment.dto;

import com.example.financial_api.investment.OrderType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OrderRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9]{1,20}$", message = "must have 1 to 20 letters or numbers")
        String symbol,

        @NotNull
        OrderType type,

        @NotNull @Min(1) @Max(1_000_000)
        Long quantity) {
}
