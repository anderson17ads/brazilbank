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
        return new Transaction(
                null,
                account.getId(),
                TransactionType.DEPOSIT,
                amount,
                account.getBalance(),
                LocalDateTime.now()
        );
    }
}
