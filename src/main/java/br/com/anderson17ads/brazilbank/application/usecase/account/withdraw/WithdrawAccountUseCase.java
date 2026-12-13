package br.com.anderson17ads.brazilbank.application.usecase.account.withdraw;

import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

public interface WithdrawAccountUseCase {
    Transaction execute(WithdrawAccountCommand command);
}
