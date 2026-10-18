package com.example.financial_api.asset.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AssetRequest(

        @NotBlank
        @Pattern(regexp = "^[A-Za-z0-9]{1,20}$", message = "must have 1 to 20 letters or numbers")
        String symbol,

        @NotBlank @Size(max = 100)
        String name,

        @NotNull
        @DecimalMin(value = "0.01", message = "must be at least 0.01")
        @Digits(integer = 15, fraction = 2, message = "must have at most 2 decimal places")
        BigDecimal price) {
}
