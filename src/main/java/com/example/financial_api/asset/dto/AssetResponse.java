package com.example.financial_api.asset.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.asset.Asset;

public record AssetResponse(Long id, String symbol, String name, BigDecimal price, Instant updatedAt) {

    public static AssetResponse from(Asset asset) {
        return new AssetResponse(
                asset.getId(), asset.getSymbol(), asset.getName(), asset.getPrice(), asset.getUpdatedAt());
    }
}
