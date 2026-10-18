package com.example.financial_api.investment;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.financial_api.account.Account;
import com.example.financial_api.account.AccountService;
import com.example.financial_api.asset.Asset;
import com.example.financial_api.asset.AssetRepository;
import com.example.financial_api.exception.BusinessRuleException;
import com.example.financial_api.exception.ResourceNotFoundException;
import com.example.financial_api.investment.dto.OrderRequest;
import com.example.financial_api.investment.dto.OrderResponse;
import com.example.financial_api.investment.dto.PortfolioResponse;
import com.example.financial_api.investment.dto.PositionResponse;
import com.example.financial_api.transaction.Transaction;
import com.example.financial_api.transaction.TransactionRepository;
import com.example.financial_api.transaction.TransactionType;

@Service
public class InvestmentService {

    private final AccountService accountService;
    private final AssetRepository assets;
    private final PositionRepository positions;
    private final InvestmentOrderRepository orders;
    private final TransactionRepository transactions;

    public InvestmentService(
            AccountService accountService,
            AssetRepository assets,
            PositionRepository positions,
            InvestmentOrderRepository orders,
            TransactionRepository transactions) {
        this.accountService = accountService;
        this.assets = assets;
        this.positions = positions;
        this.orders = orders;
        this.transactions = transactions;
    }

    // Everything below happens in ONE database transaction: the cash, the position, the order
    // and the statement line are saved together, or (on any error) none of them is.
    @Transactional
    public OrderResponse placeOrder(Long userId, Long accountId, OrderRequest request) {
        // Locks the account row, so two simultaneous orders cannot spend the same money twice
        Account account = accountService.findOwnedForUpdate(userId, accountId);

        String symbol = request.symbol().trim().toUpperCase();
        Asset asset = assets.findBySymbol(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("ASSET_NOT_FOUND", "Asset " + symbol + " not found"));

        long quantity = request.quantity();
        BigDecimal unitPrice = asset.getPrice();
        BigDecimal total = PortfolioMath.total(unitPrice, quantity);

        return request.type() == OrderType.BUY
                ? buy(account, asset, quantity, unitPrice, total)
                : sell(account, asset, quantity, unitPrice, total);
    }

    private OrderResponse buy(Account account, Asset asset, long quantity, BigDecimal unitPrice, BigDecimal total) {
        account.withdraw(total); // INSUFFICIENT_FUNDS if the balance is not enough

        Position position = positions.findByAccountIdAndAssetId(account.getId(), asset.getId())
                .orElseGet(() -> new Position(account, asset));
        position.addShares(quantity, unitPrice);
        positions.save(position);

        transactions.save(new Transaction(
                account, TransactionType.BUY, total, account.getBalance(),
                "Buy " + quantity + " x " + asset.getSymbol(), asset.getSymbol()));

        InvestmentOrder order = orders.save(
                new InvestmentOrder(account, asset, OrderType.BUY, quantity, unitPrice, total, null));
        return OrderResponse.from(order, account.getBalance());
    }

    private OrderResponse sell(Account account, Asset asset, long quantity, BigDecimal unitPrice, BigDecimal total) {
        Position position = positions.findByAccountIdAndAssetId(account.getId(), asset.getId())
                .orElseThrow(() -> new BusinessRuleException(
                        "INSUFFICIENT_POSITION", "You do not own any " + asset.getSymbol()));

        if (position.getQuantity() < quantity) {
            throw new BusinessRuleException(
                    "INSUFFICIENT_POSITION",
                    "You own " + position.getQuantity() + " shares of " + asset.getSymbol() + ", tried to sell " + quantity);
        }

        // Gain or loss = what we receive now - what those shares cost on average
        BigDecimal cost = PortfolioMath.total(position.getAveragePrice(), quantity);
        BigDecimal realizedProfit = PortfolioMath.profit(total, cost);

        position.removeShares(quantity);
        if (position.getQuantity() == 0) {
            positions.delete(position); // nothing left: the position disappears
        } else {
            positions.save(position);
        }

        account.deposit(total);

        transactions.save(new Transaction(
                account, TransactionType.SELL, total, account.getBalance(),
                "Sell " + quantity + " x " + asset.getSymbol(), asset.getSymbol()));

        InvestmentOrder order = orders.save(
                new InvestmentOrder(account, asset, OrderType.SELL, quantity, unitPrice, total, realizedProfit));
        return OrderResponse.from(order, account.getBalance());
    }

    @Transactional(readOnly = true)
    public PortfolioResponse portfolio(Long userId, Long accountId) {
        Account account = accountService.findOwned(userId, accountId);

        List<PositionResponse> items = positions.findByAccountIdOrderByAssetSymbolAsc(accountId).stream()
                .map(position -> {
                    Asset asset = position.getAsset();
                    BigDecimal cost = PortfolioMath.total(position.getAveragePrice(), position.getQuantity());
                    BigDecimal marketValue = PortfolioMath.total(asset.getPrice(), position.getQuantity());
                    BigDecimal profit = PortfolioMath.profit(marketValue, cost);

                    return new PositionResponse(
                            asset.getSymbol(),
                            asset.getName(),
                            position.getQuantity(),
                            position.getAveragePrice(),
                            asset.getPrice(),
                            marketValue,
                            cost,
                            profit,
                            PortfolioMath.percent(profit, cost));
                })
                .toList();

        BigDecimal zero = BigDecimal.ZERO.setScale(2);
        BigDecimal invested = items.stream().map(PositionResponse::cost).reduce(zero, BigDecimal::add);
        BigDecimal market = items.stream().map(PositionResponse::marketValue).reduce(zero, BigDecimal::add);
        BigDecimal profit = PortfolioMath.profit(market, invested);

        return new PortfolioResponse(
                accountId,
                account.getBalance(),
                invested,
                market,
                account.getBalance().add(market),
                profit,
                PortfolioMath.percent(profit, invested),
                items);
    }
}
