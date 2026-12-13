package br.com.anderson17ads.brazilbank.application.usecase.transaction.findById;

import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

public interface FindByIdTransactionUseCase {
    Transaction execute(FindByIdTransactionCommand command);
}
