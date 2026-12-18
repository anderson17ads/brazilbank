package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public class TransactionFactory {
    /**
     * Records a deposit that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createDeposit(Account account, Money amount, UUID idempotencyKey) {
        return create(account, TransactionType.DEPOSIT, amount, null, requireKey(idempotencyKey), null);
    }

    /**
     * Records a withdrawal that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createWithdrawal(Account account, Money amount, UUID idempotencyKey) {
        return create(account, TransactionType.WITHDRAWAL, amount, null, requireKey(idempotencyKey), null);
    }

    /**
     * Records the debit side of a transfer on the source account (already debited).
     */
    public Transaction createTransferOut(Account source, Transfer transfer) {
        return create(source, TransactionType.TRANSFER_OUT, transfer.getAmount(), transfer.getId(), null, null);
    }

    /**
     * Records the credit side of a transfer on the target account (already credited).
     */
    public Transaction createTransferIn(Account target, Transfer transfer) {
        return create(target, TransactionType.TRANSFER_IN, transfer.getAmount(), transfer.getId(), null, null);
    }

    /**
     * Records the daily yield already applied to a savings account. The yield date is what makes it unique:
     * one yield per account per day.
     */
    public Transaction createYield(Account account, Money amount, LocalDate yieldDate) {
        return create(account, TransactionType.YIELD, amount, null, null,
                Objects.requireNonNull(yieldDate, "Yield date is required"));
    }

    private static UUID requireKey(UUID idempotencyKey) {
        return Objects.requireNonNull(idempotencyKey, "Idempotency key is required");
    }

    private static Transaction create(
            Account account,
            TransactionType type,
            Money amount,
            UUID transferId,
            UUID idempotencyKey,
            LocalDate yieldDate
    ) {
        return new Transaction(
                null,
                account.getId(),
                type,
                amount,
                account.getBalance(),
                LocalDateTime.now(),
                transferId,
                idempotencyKey,
                yieldDate
        );
    }
}
