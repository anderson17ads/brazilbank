package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionFactoryTest {

    @Test
    void shouldRecordDepositWithResultingBalanceWhenCreatingDeposit() {
        // given
        UUID accountId = UUID.randomUUID();
        Account account = new Account(
                accountId, "3332ba32-a", new BigDecimal("150.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        // when
        Transaction transaction = new TransactionFactory().createDeposit(account, new BigDecimal("50.00"));

        // then
        assertThat(transaction.getId()).isNull();
        assertThat(transaction.getAccountId()).isEqualTo(accountId);
        assertThat(transaction.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(transaction.getAmount()).isEqualByComparingTo("50.00");
        assertThat(transaction.getBalanceAfter()).isEqualByComparingTo("150.00");
        assertThat(transaction.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldRecordWithdrawalWithResultingBalanceWhenCreatingWithdrawal() {
        // given
        UUID accountId = UUID.randomUUID();
        Account account = new Account(
                accountId, "3332ba32-a", new BigDecimal("70.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        // when
        Transaction transaction = new TransactionFactory().createWithdrawal(account, new BigDecimal("30.00"));

        // then
        assertThat(transaction.getAccountId()).isEqualTo(accountId);
        assertThat(transaction.getType()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(transaction.getAmount()).isEqualByComparingTo("30.00");
        assertThat(transaction.getBalanceAfter()).isEqualByComparingTo("70.00");
        assertThat(transaction.getCreatedAt()).isNotNull();
    }
}
