package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

public class ListTransactionUseCaseAdapter implements ListTransactionUseCase {
    private final CheckAccountOwnerPolicy checkAccountOwnerPolicy;
    private final TransactionRepository transactionRepository;

    public ListTransactionUseCaseAdapter(
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository
    ) {
        this.checkAccountOwnerPolicy = checkAccountOwnerPolicy;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public PageResult<Transaction> execute(ListTransactionCommand command) {
        // Without this check, the account of someone else would look like an account with no transactions.
        checkAccountOwnerPolicy.validate(command.getAccountId(), command.getCustomerId());

        return transactionRepository.findByAccountId(command.getAccountId(), command.getPage(), command.getSize());
    }
}
