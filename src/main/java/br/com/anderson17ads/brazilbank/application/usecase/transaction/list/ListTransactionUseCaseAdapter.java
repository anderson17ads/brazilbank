package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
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

    /**
     * A cursor only says where to start reading inside the account. It never gives access to another account: the
     * owner check comes first, and the account id always comes from the command, never from the cursor.
     */
    @Override
    public CursorPage<Transaction> execute(ListTransactionCommand command) {
        // Without this check, the account of someone else would look like an account with no transactions.
        checkAccountOwnerPolicy.validate(command.getAccountId(), command.getCustomerId());

        return command.getAfter()
                .map(after -> transactionRepository.findByAccountIdAfter(command.getAccountId(), after, command.getSize()))
                .orElseGet(() -> transactionRepository.findByAccountId(command.getAccountId(), command.getSize()));
    }
}
