package com.example.financial_api.investment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.financial_api.account.Account;
import com.example.financial_api.account.AccountService;
import com.example.financial_api.asset.Asset;
import com.example.financial_api.asset.AssetRepository;
import com.example.financial_api.exception.BusinessRuleException;
import com.example.financial_api.exception.ResourceNotFoundException;
import com.example.financial_api.investment.dto.OrderRequest;
import com.example.financial_api.investment.dto.OrderResponse;
import com.example.financial_api.transaction.TransactionRepository;
import com.example.financial_api.user.Role;
import com.example.financial_api.user.User;

// The service is tested ALONE: the repositories are Mockito mocks ("fake" objects whose answers
// we decide), so the test checks the business rules without any database.
@ExtendWith(MockitoExtension.class)
class InvestmentServiceTest {

    private static final long USER_ID = 7L;
    private static final long ACCOUNT_ID = 1L;
    private static final long ASSET_ID = 10L;

    @Mock
    private AccountService accountService;
    @Mock
    private AssetRepository assets;
    @Mock
    private PositionRepository positions;
    @Mock
    private InvestmentOrderRepository orders;
    @Mock
    private TransactionRepository transactions;

    private InvestmentService service;
    private Account account;
    private Asset petr4;

    @BeforeEach
    void setUp() {
        service = new InvestmentService(accountService, assets, positions, orders, transactions);

        account = new Account(new User("Ana", "ana@example.com", "hash", Role.USER), "Main account");
        ReflectionTestUtils.setField(account, "id", ACCOUNT_ID); // ids are normally set by the database

        petr4 = new Asset("PETR4", "Petrobras", new BigDecimal("35.00"));
        ReflectionTestUtils.setField(petr4, "id", ASSET_ID);
    }

    private void givenTheAccountAndTheAsset() {
        when(accountService.findOwnedForUpdate(USER_ID, ACCOUNT_ID)).thenReturn(account);
        when(assets.findBySymbol("PETR4")).thenReturn(Optional.of(petr4));
    }

    private void givenOrdersAreSaved() {
        when(orders.save(any(InvestmentOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Position positionOf(long quantity, String averagePrice) {
        Position position = new Position(account, petr4);
        position.addShares(quantity, new BigDecimal(averagePrice));
        return position;
    }

    @Test
    void buyDebitsTheCashAndCreatesThePosition() {
        givenTheAccountAndTheAsset();
        givenOrdersAreSaved();
        account.deposit(new BigDecimal("1000.00"));
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.empty());

        OrderResponse response = service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("petr4", OrderType.BUY, 10L));

        assertThat(response.total()).isEqualByComparingTo("350.00");
        assertThat(response.balanceAfter()).isEqualByComparingTo("650.00");
        assertThat(response.symbol()).isEqualTo("PETR4"); // "petr4" was normalized

        ArgumentCaptor<Position> saved = ArgumentCaptor.forClass(Position.class);
        verify(positions).save(saved.capture());
        assertThat(saved.getValue().getQuantity()).isEqualTo(10);
        assertThat(saved.getValue().getAveragePrice()).isEqualByComparingTo("35.0000");
    }

    @Test
    void buyingMoreRecalculatesTheAveragePrice() {
        givenTheAccountAndTheAsset();
        givenOrdersAreSaved();
        account.deposit(new BigDecimal("1000.00"));
        Position owned = positionOf(10, "35.00");
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.of(owned));
        petr4.changePrice(new BigDecimal("40.00"));

        service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.BUY, 10L));

        assertThat(owned.getQuantity()).isEqualTo(20);
        assertThat(owned.getAveragePrice()).isEqualByComparingTo("37.5000"); // (10x35 + 10x40) / 20
        assertThat(account.getBalance()).isEqualByComparingTo("600.00");
    }

    @Test
    void buyWithoutEnoughMoneyChangesNothing() {
        givenTheAccountAndTheAsset();
        account.deposit(new BigDecimal("100.00"));

        assertThatThrownBy(() -> service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.BUY, 10L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Insufficient funds");

        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
        verify(positions, never()).save(any());
        verify(orders, never()).save(any());
        verify(transactions, never()).save(any());
    }

    @Test
    void sellCreditsTheCashAndReportsTheRealizedProfit() {
        givenTheAccountAndTheAsset();
        givenOrdersAreSaved();
        Position owned = positionOf(10, "35.00");
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.of(owned));
        petr4.changePrice(new BigDecimal("45.00"));

        OrderResponse response = service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.SELL, 4L));

        assertThat(response.total()).isEqualByComparingTo("180.00");          // 4 x 45.00
        assertThat(response.realizedProfit()).isEqualByComparingTo("40.00");  // 180.00 - 4 x 35.00
        assertThat(account.getBalance()).isEqualByComparingTo("180.00");
        assertThat(owned.getQuantity()).isEqualTo(6);
        assertThat(owned.getAveragePrice()).isEqualByComparingTo("35.0000");  // selling keeps the average
        verify(positions).save(owned);
    }

    @Test
    void sellingEverythingRemovesThePosition() {
        givenTheAccountAndTheAsset();
        givenOrdersAreSaved();
        Position owned = positionOf(10, "35.00");
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.of(owned));

        service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.SELL, 10L));

        verify(positions).delete(owned);
        verify(positions, never()).save(any());
    }

    @Test
    void cannotSellMoreThanOwned() {
        givenTheAccountAndTheAsset();
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.of(positionOf(5, "35.00")));

        assertThatThrownBy(() -> service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.SELL, 10L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("You own 5");

        assertThat(account.getBalance()).isEqualByComparingTo("0.00");
        verify(orders, never()).save(any());
    }

    @Test
    void cannotSellSomethingNotOwned() {
        givenTheAccountAndTheAsset();
        when(positions.findByAccountIdAndAssetId(ACCOUNT_ID, ASSET_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("PETR4", OrderType.SELL, 1L)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("do not own");
    }

    @Test
    void unknownAssetIsNotFound() {
        when(accountService.findOwnedForUpdate(USER_ID, ACCOUNT_ID)).thenReturn(account);
        when(assets.findBySymbol("NOPE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.placeOrder(USER_ID, ACCOUNT_ID, new OrderRequest("nope", OrderType.BUY, 1L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
