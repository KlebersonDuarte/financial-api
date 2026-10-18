package com.example.financial_api.investment;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestmentOrderRepository extends JpaRepository<InvestmentOrder, Long> {
}
