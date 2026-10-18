package com.example.financial_api.asset;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.financial_api.asset.dto.AssetRequest;
import com.example.financial_api.asset.dto.AssetResponse;
import com.example.financial_api.asset.dto.PriceUpdateRequest;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/assets")
@Tag(name = "Assets")
@SecurityRequirement(name = "bearerAuth")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public List<AssetResponse> list(@RequestParam(required = false) String search) {
        return assetService.list(search);
    }

    @GetMapping("/{symbol}")
    public AssetResponse get(@PathVariable String symbol) {
        return assetService.get(symbol);
    }

    // ADMIN only (see SecurityConfig)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse create(@Valid @RequestBody AssetRequest request) {
        return assetService.create(request);
    }

    // ADMIN only (see SecurityConfig)
    @PutMapping("/{symbol}/price")
    public AssetResponse updatePrice(@PathVariable String symbol, @Valid @RequestBody PriceUpdateRequest request) {
        return assetService.updatePrice(symbol, request);
    }
}
