package com.example.financial_api.account;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.financial_api.account.dto.AccountResponse;
import com.example.financial_api.account.dto.CreateAccountRequest;
import com.example.financial_api.account.dto.MoneyRequest;
import com.example.financial_api.common.PageResponse;
import com.example.financial_api.security.AuthenticatedUser;
import com.example.financial_api.transaction.TransactionType;
import com.example.financial_api.transaction.dto.TransactionResponse;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

// The user comes from the token (@AuthenticationPrincipal), never from the URL or the body,
// so nobody can act as someone else by changing a number in the request.
@RestController
@RequestMapping("/api/v1/accounts")
@Tag(name = "Accounts")
@SecurityRequirement(name = "bearerAuth")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CreateAccountRequest request) {
        return accountService.create(user.id(), request);
    }

    @GetMapping
    public List<AccountResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return accountService.list(user.id());
    }

    @GetMapping("/{accountId}")
    public AccountResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long accountId) {
        return accountService.get(user.id(), accountId);
    }

    @PostMapping("/{accountId}/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse deposit(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long accountId,
            @Valid @RequestBody MoneyRequest request) {
        return accountService.deposit(user.id(), accountId, request);
    }

    @PostMapping("/{accountId}/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse withdraw(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long accountId,
            @Valid @RequestBody MoneyRequest request) {
        return accountService.withdraw(user.id(), accountId, request);
    }

    @GetMapping("/{accountId}/transactions")
    public PageResponse<TransactionResponse> transactions(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long accountId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return accountService.history(user.id(), accountId, type, page, size);
    }
}
