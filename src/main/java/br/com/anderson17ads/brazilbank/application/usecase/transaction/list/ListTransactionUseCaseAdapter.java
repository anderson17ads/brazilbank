package br.com.anderson17ads.brazilbank.application.usecase.transaction.list;

import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

public class ListTransactionUseCaseAdapter implements ListTransactionUseCase {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public ListTransactionUseCaseAdapter(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public PageResult<Transaction> execute(ListTransactionCommand command) {
        // Without this check, an unknown account would look like an account with no transactions.
        if (!accountRepository.existsById(command.getAccountId())) {
            throw new AccountNotFoundException(command.getAccountId());
        }

        return transactionRepository.findByAccountId(command.getAccountId(), command.getPage(), command.getSize());
    }
}
