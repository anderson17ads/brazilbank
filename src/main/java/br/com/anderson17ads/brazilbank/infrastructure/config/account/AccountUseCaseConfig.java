package br.com.anderson17ads.brazilbank.infrastructure.config.account;

import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.policy.AccountNumberPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.MaxAccountsPerCustomerPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.SavingsYieldPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.policy.EndOfDayBalancePolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AccountUseCaseConfig {
    @Bean
    public CreateAccountUseCase createAccountUseCase(
            AccountRepository accountRepository,
            CustomerRepository customerRepository,
            AccountNumberPolicy accountNumberPolicy,
            CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy,
            MaxAccountsPerCustomerPolicy maxAccountsPerCustomerPolicy,
            UnitOfWork unitOfWork
    ) {
        return new CreateAccountUseCaseAdapter(
                accountRepository,
                customerRepository,
                accountNumberPolicy,
                checkCustomerExistsByUuidPolicy,
                maxAccountsPerCustomerPolicy,
                unitOfWork
        );
    }

    @Bean
    public ListAccountUseCase listAccountUseCase(
            AccountRepository accountRepository
    ) {
        return new ListAccountUseCaseAdapter(accountRepository);
    }

    @Bean
    public DepositAccountUseCase depositAccountUseCase(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        return new DepositAccountUseCaseAdapter(
                accountRepository,
                checkAccountOwnerPolicy,
                transactionRepository,
                transactionFactory,
                unitOfWork
        );
    }

    @Bean
    public WithdrawAccountUseCase withdrawAccountUseCase(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        return new WithdrawAccountUseCaseAdapter(
                accountRepository,
                checkAccountOwnerPolicy,
                transactionRepository,
                transactionFactory,
                unitOfWork
        );
    }

    @Bean
    public CloseAccountUseCase closeAccountUseCase(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            UnitOfWork unitOfWork
    ) {
        return new CloseAccountUseCaseAdapter(accountRepository, checkAccountOwnerPolicy, unitOfWork);
    }

    @Bean
    public PayDailyYieldUseCase payDailyYieldUseCase(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            SavingsYieldPolicy savingsYieldPolicy,
            EndOfDayBalancePolicy endOfDayBalancePolicy,
            UnitOfWork unitOfWork
    ) {
        return new PayDailyYieldUseCaseAdapter(
                accountRepository,
                transactionRepository,
                transactionFactory,
                savingsYieldPolicy,
                endOfDayBalancePolicy,
                unitOfWork
        );
    }

    @Bean
    public ListYieldEligibleAccountsUseCase listYieldEligibleAccountsUseCase(AccountRepository accountRepository) {
        return new ListYieldEligibleAccountsUseCaseAdapter(accountRepository);
    }
}
