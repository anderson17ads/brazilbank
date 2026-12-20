package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

public interface ListTransactionUseCase {
    CursorPage<Transaction> execute(ListTransactionCommand command);
}
