package br.com.anderson17ads.brazilbank.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The database is the last line of defense: it refuses invalid data even if a bug skips the domain rules.
 */
class DatabaseConstraintsIntegrationTest extends IntegrationTest {

    private UUID accountId;

    @BeforeEach
    void setUp() {
        accountId = givenAccount(givenCustomer(), "10.00");
    }

    @Test
    void shouldRefuseNegativeBalance() {
        assertRefused("balance", "UPDATE accounts SET balance = -0.01 WHERE id = ?", accountId);
    }

    @Test
    void shouldRefuseClosedAccountWithBalance() {
        assertRefused("accounts_closed_with_zero_balance",
                "UPDATE accounts SET deleted_at = now() WHERE id = ?", accountId);
    }

    @Test
    void shouldRefuseAccountWithoutCustomer() {
        assertRefused("accounts_customer_id_fkey",
                "UPDATE accounts SET customer_id = ? WHERE id = ?", UUID.randomUUID(), accountId);
    }

    @Test
    void shouldRefuseEmailThatIsNotNormalized() {
        assertRefused("customers_email_normalized", "UPDATE customers SET email = 'Maria@Example.com'");
    }

    @Test
    void shouldRefuseDepositWithoutIdempotencyKey() {
        assertRefused("transactions_idempotency_key_consistency",
                "INSERT INTO transactions (id, account_id, type, amount, balance_after, created_at) "
                        + "VALUES (?, ?, 'DEPOSIT', 1, 11, now())",
                UUID.randomUUID(), accountId);
    }

    @Test
    void shouldRefuseYieldWithoutTheDayItRefersTo() {
        assertRefused("transactions_yield_date_consistency",
                "INSERT INTO transactions (id, account_id, type, amount, balance_after, created_at) "
                        + "VALUES (?, ?, 'YIELD', 0.01, 10.01, now())",
                UUID.randomUUID(), accountId);
    }

    @Test
    void shouldRefuseSecondYieldForTheSameDay() {
        String yield = "INSERT INTO transactions (id, account_id, type, amount, balance_after, created_at, yield_date) "
                + "VALUES (?, ?, 'YIELD', 0.01, 10.01, now(), DATE '2026-12-17')";
        jdbcTemplate.update(yield, UUID.randomUUID(), accountId);

        assertRefused("transactions_account_yield_date_unique", yield, UUID.randomUUID(), accountId);
    }

    private void assertRefused(String constraint, String sql, Object... args) {
        assertThatThrownBy(() -> jdbcTemplate.update(sql, args))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
