package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;

import java.time.LocalDateTime;
import java.util.UUID;

public class TransactionFactory {
    /**
     * Records a deposit that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createDeposit(Account account, Money amount) {
        return create(account, TransactionType.DEPOSIT, amount, null);
    }

    /**
     * Records a withdrawal that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createWithdrawal(Account account, Money amount) {
        return create(account, TransactionType.WITHDRAWAL, amount, null);
    }

    /**
     * Records the debit side of a transfer on the source account (already debited).
     */
    public Transaction createTransferOut(Account source, Transfer transfer) {
        return create(source, TransactionType.TRANSFER_OUT, transfer.getAmount(), transfer.getId());
    }

    /**
     * Records the credit side of a transfer on the target account (already credited).
     */
    public Transaction createTransferIn(Account target, Transfer transfer) {
        return create(target, TransactionType.TRANSFER_IN, transfer.getAmount(), transfer.getId());
    }

    private static Transaction create(Account account, TransactionType type, Money amount, UUID transferId) {
        return new Transaction(
                null,
                account.getId(),
                type,
                amount,
                account.getBalance(),
                LocalDateTime.now(),
                transferId
        );
    }
}
