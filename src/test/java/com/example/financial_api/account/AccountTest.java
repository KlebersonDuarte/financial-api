package com.example.financial_api.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.financial_api.exception.BusinessRuleException;
import com.example.financial_api.user.Role;
import com.example.financial_api.user.User;

class AccountTest {

    private Account account;

    @BeforeEach
    void setUp() {
        account = new Account(new User("Ana", "ana@example.com", "hash", Role.USER), "Main account");
    }

    @Test
    void startsWithAZeroBalance() {
        assertThat(account.getBalance()).isEqualByComparingTo("0.00");
    }

    @Test
    void depositIncreasesTheBalance() {
        account.deposit(new BigDecimal("100.50"));
        account.deposit(new BigDecimal("0.25"));

        assertThat(account.getBalance()).isEqualByComparingTo("100.75");
    }

    @Test
    void withdrawDecreasesTheBalance() {
        account.deposit(new BigDecimal("100.00"));
        account.withdraw(new BigDecimal("40.10"));

        assertThat(account.getBalance()).isEqualByComparingTo("59.90");
    }

    @Test
    void canWithdrawTheWholeBalance() {
        account.deposit(new BigDecimal("100.00"));
        account.withdraw(new BigDecimal("100.00"));

        assertThat(account.getBalance()).isEqualByComparingTo("0.00");
    }

    @Test
    void cannotWithdrawMoreThanTheBalance() {
        account.deposit(new BigDecimal("100.00"));

        assertThatThrownBy(() -> account.withdraw(new BigDecimal("100.01")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Insufficient funds");

        assertThat(account.getBalance()).isEqualByComparingTo("100.00"); // untouched
    }

    @Test
    void amountsMustBePositive() {
        assertThatThrownBy(() -> account.deposit(BigDecimal.ZERO)).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> account.deposit(new BigDecimal("-5"))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> account.withdraw(new BigDecimal("-5"))).isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> account.deposit(null)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void decimalsAreExact() {
        // 0.1 + 0.2 is 0.30000000000000004 with double. With BigDecimal it is exactly 0.30.
        account.deposit(new BigDecimal("0.10"));
        account.deposit(new BigDecimal("0.20"));

        assertThat(account.getBalance()).isEqualByComparingTo("0.30");
    }
}
