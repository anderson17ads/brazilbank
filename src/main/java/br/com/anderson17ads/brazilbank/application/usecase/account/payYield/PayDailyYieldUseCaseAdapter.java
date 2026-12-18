package br.com.anderson17ads.brazilbank.application.usecase.account.payYield;

import br.com.anderson17ads.brazilbank.application.command.account.PayDailyYieldCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.account.policy.SavingsYieldPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Pays the yield of one day to one account, at most once. Safe to call again for the same account and day
 * (a job restarted after a failure, two instances running the job): the repetition pays nothing.
 */
public class PayDailyYieldUseCaseAdapter implements PayDailyYieldUseCase {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionFactory transactionFactory;
    private final SavingsYieldPolicy savingsYieldPolicy;
    private final UnitOfWork unitOfWork;

    public PayDailyYieldUseCaseAdapter(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            SavingsYieldPolicy savingsYieldPolicy,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.savingsYieldPolicy = savingsYieldPolicy;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Optional<Transaction> execute(PayDailyYieldCommand command) {
        return unitOfWork.execute(() -> payOnce(command));
    }

    /**
     * Everything is checked after the lock: a deposit, a withdrawal or the account closing at the same moment
     * waits, and a second payment for the same day finds the first one.
     */
    private Optional<Transaction> payOnce(PayDailyYieldCommand command) {
        Account account = accountRepository.findByIdWithLock(command.getAccountId())
                .orElseThrow(() -> new AccountNotFoundException(command.getAccountId()));
        LocalDate yieldDate = command.getYieldDate();

        if (!account.earnsYieldOn(yieldDate)
                || transactionRepository.existsYieldByAccountIdAndYieldDate(account.getId(), yieldDate)) {
            return Optional.empty();
        }

        Money yield = savingsYieldPolicy.calculate(account.getBalance());
        if (!yield.isPositive()) {
            return Optional.empty();
        }
        return Optional.of(pay(account, yield, yieldDate));
    }

    private Transaction pay(Account account, Money yield, LocalDate yieldDate) {
        account.deposit(yield);
        accountRepository.save(account);
        return transactionRepository.save(transactionFactory.createYield(account, yield, yieldDate));
    }
}
