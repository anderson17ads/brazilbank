package br.com.anderson17ads.brazilbank.application.usecase.account.payYield;

import br.com.anderson17ads.brazilbank.application.command.account.PayDailyYieldCommand;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

import java.util.Optional;

public interface PayDailyYieldUseCase {
    /**
     * @return the yield transaction, or empty when nothing was paid now (already paid for that day,
     * account not eligible, or a balance too small to earn a cent)
     */
    Optional<Transaction> execute(PayDailyYieldCommand command);
}
