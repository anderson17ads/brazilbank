package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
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

    @Test
    void shouldRecordBothLegsLinkedToTheTransferWhenCreatingTransferTransactions() {
        // given
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();
        Account source = new Account(
                sourceId, "0000000001-8", new BigDecimal("75.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );
        Account target = new Account(
                targetId, "0000000002-6", new BigDecimal("125.00"), UUID.randomUUID(),
                AccountType.SAVINGS, LocalDateTime.now(), null, null, 0L
        );
        Transfer transfer = new Transfer(transferId, sourceId, targetId, new BigDecimal("25.00"), LocalDateTime.now());
        TransactionFactory factory = new TransactionFactory();

        // when
        Transaction out = factory.createTransferOut(source, transfer);
        Transaction in = factory.createTransferIn(target, transfer);

        // then
        assertThat(out.getAccountId()).isEqualTo(sourceId);
        assertThat(out.getType()).isEqualTo(TransactionType.TRANSFER_OUT);
        assertThat(out.getAmount()).isEqualByComparingTo("25.00");
        assertThat(out.getBalanceAfter()).isEqualByComparingTo("75.00");
        assertThat(out.getTransferId()).isEqualTo(transferId);

        assertThat(in.getAccountId()).isEqualTo(targetId);
        assertThat(in.getType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(in.getBalanceAfter()).isEqualByComparingTo("125.00");
        assertThat(in.getTransferId()).isEqualTo(transferId);
    }

    @Test
    void shouldNotLinkToAnyTransferWhenCreatingDeposit() {
        Account account = new Account(
                UUID.randomUUID(), "0000000001-8", new BigDecimal("10.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        Transaction deposit = new TransactionFactory().createDeposit(account, new BigDecimal("10.00"));

        assertThat(deposit.getTransferId()).isNull();
    }
}
