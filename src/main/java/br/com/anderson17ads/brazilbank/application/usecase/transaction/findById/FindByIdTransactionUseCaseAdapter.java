package br.com.anderson17ads.brazilbank.application.usecase.transaction.findById;

import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.exception.TransactionNotFoundException;

public class FindByIdTransactionUseCaseAdapter implements FindByIdTransactionUseCase {
    private final CheckAccountOwnerPolicy checkAccountOwnerPolicy;
    private final TransactionRepository transactionRepository;

    public FindByIdTransactionUseCaseAdapter(
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository
    ) {
        this.checkAccountOwnerPolicy = checkAccountOwnerPolicy;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public Transaction execute(FindByIdTransactionCommand command) {
        checkAccountOwnerPolicy.validate(command.getAccountId(), command.getCustomerId());

        // Searching by id AND account: a transaction of another account is reported as not found.
        return transactionRepository.findByIdAndAccountId(command.getTransactionId(), command.getAccountId())
                .orElseThrow(() -> new TransactionNotFoundException(command.getAccountId(), command.getTransactionId()));
    }
}
