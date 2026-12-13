package br.com.anderson17ads.brazilbank.application.usecase.account.deposit;

import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

public interface DepositAccountUseCase {
    Transaction execute(DepositAccountCommand command);
}
