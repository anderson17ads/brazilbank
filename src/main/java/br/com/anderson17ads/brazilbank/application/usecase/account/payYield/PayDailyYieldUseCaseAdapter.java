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
import br.com.anderson17ads.brazilbank.domain.transaction.policy.EndOfDayBalancePolicy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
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
    private final EndOfDayBalancePolicy endOfDayBalancePolicy;
    private final UnitOfWork unitOfWork;

    public PayDailyYieldUseCaseAdapter(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            SavingsYieldPolicy savingsYieldPolicy,
            EndOfDayBalancePolicy endOfDayBalancePolicy,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionFactory = transactionFactory;
        this.savingsYieldPolicy = savingsYieldPolicy;
        this.endOfDayBalancePolicy = endOfDayBalancePolicy;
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
        Account account = accountRepository.findByIdWithLock(command.accountId())
                .orElseThrow(() -> new AccountNotFoundException(command.accountId()));
        LocalDate yieldDate = command.yieldDate();

        if (!account.earnsYieldOn(yieldDate)
                || transactionRepository.existsYieldByAccountIdAndYieldDate(account.getId(), yieldDate)) {
            return Optional.empty();
        }

        Money yield = savingsYieldPolicy.calculate(balanceAtTheEndOf(yieldDate, account));
        if (!yield.isPositive()) {
            return Optional.empty();
        }
        return Optional.of(pay(account, yield, yieldDate));
    }

    /**
     * A deposit made after the day (e.g. this morning, before the job ran) does not earn for it.
     */
    private Money balanceAtTheEndOf(LocalDate day, Account account) {
        LocalDateTime endOfDay = day.plusDays(1).atStartOfDay();
        List<Transaction> madeAfterTheDay = transactionRepository.findByAccountIdMadeSince(account.getId(), endOfDay);
        return endOfDayBalancePolicy.calculate(account.getBalance(), day, madeAfterTheDay);
    }

    private Transaction pay(Account account, Money yield, LocalDate yieldDate) {
        account.deposit(yield);
        accountRepository.save(account);
        return transactionRepository.save(transactionFactory.createYield(account, yield, yieldDate));
    }
}
