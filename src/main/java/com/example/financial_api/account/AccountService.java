package com.example.financial_api.account;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.financial_api.account.dto.AccountResponse;
import com.example.financial_api.account.dto.CreateAccountRequest;
import com.example.financial_api.account.dto.MoneyRequest;
import com.example.financial_api.common.PageResponse;
import com.example.financial_api.exception.ResourceNotFoundException;
import com.example.financial_api.transaction.Transaction;
import com.example.financial_api.transaction.TransactionRepository;
import com.example.financial_api.transaction.TransactionType;
import com.example.financial_api.transaction.dto.TransactionResponse;
import com.example.financial_api.user.User;
import com.example.financial_api.user.UserRepository;

// @Transactional = everything inside the method is ONE unit: it all happens, or none of it does.
// A failure halfway (for example "insufficient funds") undoes every change made so far.
@Service
public class AccountService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final UserRepository users;

    public AccountService(AccountRepository accounts, TransactionRepository transactions, UserRepository users) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.users = users;
    }

    @Transactional
    public AccountResponse create(Long userId, CreateAccountRequest request) {
        User owner = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));

        return AccountResponse.from(accounts.save(new Account(owner, request.name().trim())));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list(Long userId) {
        return accounts.findByOwnerIdOrderByIdAsc(userId).stream().map(AccountResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long userId, Long accountId) {
        return AccountResponse.from(findOwned(userId, accountId));
    }

    @Transactional
    public TransactionResponse deposit(Long userId, Long accountId, MoneyRequest request) {
        Account account = findOwnedForUpdate(userId, accountId);
        account.deposit(request.amount());

        Transaction transaction = transactions.save(new Transaction(
                account, TransactionType.DEPOSIT, request.amount(), account.getBalance(), request.description(), null));
        return TransactionResponse.from(transaction);
    }

    @Transactional
    public TransactionResponse withdraw(Long userId, Long accountId, MoneyRequest request) {
        Account account = findOwnedForUpdate(userId, accountId);
        account.withdraw(request.amount()); // throws INSUFFICIENT_FUNDS: nothing is saved

        Transaction transaction = transactions.save(new Transaction(
                account, TransactionType.WITHDRAWAL, request.amount(), account.getBalance(), request.description(),
                null));
        return TransactionResponse.from(transaction);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> history(
            Long userId, Long accountId, TransactionType type, int page, int size) {
        findOwned(userId, accountId); // 404 if it is not the user's account

        // Newest first; the id breaks ties between transactions created at the same instant
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        var result = (type == null)
                ? transactions.findByAccountId(accountId, pageable)
                : transactions.findByAccountIdAndType(accountId, type, pageable);

        return PageResponse.from(result, TransactionResponse::from);
    }

    // ---- used by other services (they run inside their own transaction) ----

    public Account findOwned(Long userId, Long accountId) {
        return accounts.findByIdAndOwnerId(accountId, userId).orElseThrow(AccountService::notFound);
    }

    public Account findOwnedForUpdate(Long userId, Long accountId) {
        return accounts.findByIdAndOwnerIdForUpdate(accountId, userId).orElseThrow(AccountService::notFound);
    }

    // 404 and not 403: we do not even confirm that someone else's account exists
    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("ACCOUNT_NOT_FOUND", "Account not found");
    }
}
