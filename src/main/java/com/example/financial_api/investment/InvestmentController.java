package com.example.financial_api.investment;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.financial_api.investment.dto.OrderRequest;
import com.example.financial_api.investment.dto.OrderResponse;
import com.example.financial_api.investment.dto.PortfolioResponse;
import com.example.financial_api.security.AuthenticatedUser;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
@Tag(name = "Investments")
@SecurityRequirement(name = "bearerAuth")
public class InvestmentController {

    private final InvestmentService investmentService;

    public InvestmentController(InvestmentService investmentService) {
        this.investmentService = investmentService;
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long accountId,
            @Valid @RequestBody OrderRequest request) {
        return investmentService.placeOrder(user.id(), accountId, request);
    }

    @GetMapping("/portfolio")
    public PortfolioResponse portfolio(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long accountId) {
        return investmentService.portfolio(user.id(), accountId);
    }
}
