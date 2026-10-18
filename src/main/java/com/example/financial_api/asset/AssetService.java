package com.example.financial_api.asset;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.financial_api.asset.dto.AssetRequest;
import com.example.financial_api.asset.dto.AssetResponse;
import com.example.financial_api.asset.dto.PriceUpdateRequest;
import com.example.financial_api.exception.ConflictException;
import com.example.financial_api.exception.ResourceNotFoundException;

@Service
public class AssetService {

    private final AssetRepository assets;

    public AssetService(AssetRepository assets) {
        this.assets = assets;
    }

    @Transactional(readOnly = true)
    public List<AssetResponse> list(String search) {
        List<Asset> found = (search == null || search.isBlank())
                ? assets.findAllByOrderBySymbolAsc()
                : assets.findBySymbolContainingIgnoreCaseOrNameContainingIgnoreCaseOrderBySymbolAsc(
                        search.trim(), search.trim());
        return found.stream().map(AssetResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AssetResponse get(String symbol) {
        return AssetResponse.from(findBySymbol(symbol));
    }

    @Transactional
    public AssetResponse create(AssetRequest request) {
        String symbol = request.symbol().trim().toUpperCase();

        if (assets.existsBySymbol(symbol)) {
            throw new ConflictException("ASSET_ALREADY_EXISTS", "Asset " + symbol + " already exists");
        }

        return AssetResponse.from(assets.save(new Asset(symbol, request.name().trim(), request.price())));
    }

    @Transactional
    public AssetResponse updatePrice(String symbol, PriceUpdateRequest request) {
        Asset asset = findBySymbol(symbol);
        asset.changePrice(request.price()); // saved automatically when the transaction commits
        return AssetResponse.from(asset);
    }

    private Asset findBySymbol(String symbol) {
        String normalized = symbol.trim().toUpperCase();
        return assets.findBySymbol(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("ASSET_NOT_FOUND", "Asset " + normalized + " not found"));
    }
}
