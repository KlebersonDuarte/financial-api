package com.example.financial_api.investment;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PositionRepository extends JpaRepository<Position, Long> {
    Optional<Position> findByAccountIdAndAssetId(Long accountId, Long assetId);

    List<Position> findByAccountIdOrderByAssetSymbolAsc(Long accountId);
}
