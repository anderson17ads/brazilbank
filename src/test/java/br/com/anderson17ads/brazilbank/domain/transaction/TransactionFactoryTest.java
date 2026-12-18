package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionFactoryTest {

    private static final UUID KEY = UUID.randomUUID();

    @Test
    void shouldRecordDepositWithResultingBalanceWhenCreatingDeposit() {
        // given
        UUID accountId = UUID.randomUUID();
        Account account = new Account(
                accountId, AccountNumber.restore("3332ba32-a"), Money.of("150.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        // when
        Transaction transaction = new TransactionFactory().createDeposit(account, Money.of("50.00"), KEY);

        // then
        assertThat(transaction.getId()).isNull();
        assertThat(transaction.getAccountId()).isEqualTo(accountId);
        assertThat(transaction.getType()).isEqualTo(TransactionType.DEPOSIT);
        assertThat(transaction.getAmount()).isEqualTo(Money.of("50.00"));
        assertThat(transaction.getBalanceAfter()).isEqualTo(Money.of("150.00"));
        assertThat(transaction.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldRecordWithdrawalWithResultingBalanceWhenCreatingWithdrawal() {
        // given
        UUID accountId = UUID.randomUUID();
        Account account = new Account(
                accountId, AccountNumber.restore("3332ba32-a"), Money.of("70.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        // when
        Transaction transaction = new TransactionFactory().createWithdrawal(account, Money.of("30.00"), KEY);

        // then
        assertThat(transaction.getAccountId()).isEqualTo(accountId);
        assertThat(transaction.getType()).isEqualTo(TransactionType.WITHDRAWAL);
        assertThat(transaction.getAmount()).isEqualTo(Money.of("30.00"));
        assertThat(transaction.getBalanceAfter()).isEqualTo(Money.of("70.00"));
        assertThat(transaction.getCreatedAt()).isNotNull();
    }

    @Test
    void shouldRecordBothLegsLinkedToTheTransferWhenCreatingTransferTransactions() {
        // given
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID transferId = UUID.randomUUID();
        Account source = new Account(
                sourceId, AccountNumber.restore("0000000001-8"), Money.of("75.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );
        Account target = new Account(
                targetId, AccountNumber.restore("0000000002-6"), Money.of("125.00"), UUID.randomUUID(),
                AccountType.SAVINGS, LocalDateTime.now(), null, null, 0L
        );
        Transfer transfer = new Transfer(transferId, sourceId, targetId, Money.of("25.00"), UUID.randomUUID(), LocalDateTime.now());
        TransactionFactory factory = new TransactionFactory();

        // when
        Transaction out = factory.createTransferOut(source, transfer);
        Transaction in = factory.createTransferIn(target, transfer);

        // then
        assertThat(out.getAccountId()).isEqualTo(sourceId);
        assertThat(out.getType()).isEqualTo(TransactionType.TRANSFER_OUT);
        assertThat(out.getAmount()).isEqualTo(Money.of("25.00"));
        assertThat(out.getBalanceAfter()).isEqualTo(Money.of("75.00"));
        assertThat(out.getTransferId()).isEqualTo(transferId);

        assertThat(in.getAccountId()).isEqualTo(targetId);
        assertThat(in.getType()).isEqualTo(TransactionType.TRANSFER_IN);
        assertThat(in.getBalanceAfter()).isEqualTo(Money.of("125.00"));
        assertThat(in.getTransferId()).isEqualTo(transferId);
    }

    @Test
    void shouldNotLinkToAnyTransferWhenCreatingDeposit() {
        Account account = new Account(
                UUID.randomUUID(), AccountNumber.restore("0000000001-8"), Money.of("10.00"), UUID.randomUUID(),
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        );

        Transaction deposit = new TransactionFactory().createDeposit(account, Money.of("10.00"), KEY);

        assertThat(deposit.getTransferId()).isNull();
        assertThat(deposit.getIdempotencyKey()).isEqualTo(KEY);
    }

    @Test
    void shouldRecordYieldWithItsDayAndWithoutKeyWhenCreatingYield() {
        // given
        UUID accountId = UUID.randomUUID();
        Account account = new Account(
                accountId, AccountNumber.restore("3332ba32-a"), Money.of("1000.16"), UUID.randomUUID(),
                AccountType.SAVINGS, LocalDateTime.now(), null, null, 0L
        );

        // when
        Transaction transaction = new TransactionFactory()
                .createYield(account, Money.of("0.16"), LocalDate.of(2026, 12, 17));

        // then
        assertThat(transaction.getAccountId()).isEqualTo(accountId);
        assertThat(transaction.getType()).isEqualTo(TransactionType.YIELD);
        assertThat(transaction.getAmount()).isEqualTo(Money.of("0.16"));
        assertThat(transaction.getBalanceAfter()).isEqualTo(Money.of("1000.16"));
        assertThat(transaction.getYieldDate()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(transaction.getIdempotencyKey()).isNull();
        assertThat(transaction.getTransferId()).isNull();
    }

    @Test
    void shouldLeaveYieldDateEmptyWhenCreatingAnyOtherType() {
        Account account = new Account(
                UUID.randomUUID(), AccountNumber.restore("3332ba32-a"), Money.of("150.00"), UUID.randomUUID(),
                AccountType.SAVINGS, LocalDateTime.now(), null, null, 0L
        );

        assertThat(new TransactionFactory().createDeposit(account, Money.of("50.00"), KEY).getYieldDate()).isNull();
    }
}
