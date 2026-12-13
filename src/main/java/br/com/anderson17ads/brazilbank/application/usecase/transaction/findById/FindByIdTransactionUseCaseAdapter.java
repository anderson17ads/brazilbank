package br.com.anderson17ads.brazilbank.application.usecase.transaction.findById;

import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.exception.TransactionNotFoundException;

public class FindByIdTransactionUseCaseAdapter implements FindByIdTransactionUseCase {
    private final TransactionRepository transactionRepository;

    public FindByIdTransactionUseCaseAdapter(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public Transaction execute(FindByIdTransactionCommand command) {
        // Searching by id AND account: a transaction of another account is reported as not found.
        return transactionRepository.findByIdAndAccountId(command.getTransactionId(), command.getAccountId())
                .orElseThrow(() -> new TransactionNotFoundException(command.getAccountId(), command.getTransactionId()));
    }
}
