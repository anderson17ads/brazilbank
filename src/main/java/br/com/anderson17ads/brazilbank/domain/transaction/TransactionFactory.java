package br.com.anderson17ads.brazilbank.domain.transaction;

import br.com.anderson17ads.brazilbank.domain.account.Account;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionFactory {
    /**
     * Records a deposit that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createDeposit(Account account, BigDecimal amount) {
        return create(account, TransactionType.DEPOSIT, amount);
    }

    /**
     * Records a withdrawal that was already applied to the account,
     * capturing the resulting balance for the statement.
     */
    public Transaction createWithdrawal(Account account, BigDecimal amount) {
        return create(account, TransactionType.WITHDRAWAL, amount);
    }

    private static Transaction create(Account account, TransactionType type, BigDecimal amount) {
        return new Transaction(
                null,
                account.getId(),
                type,
                amount,
                account.getBalance(),
                LocalDateTime.now()
        );
    }
}
