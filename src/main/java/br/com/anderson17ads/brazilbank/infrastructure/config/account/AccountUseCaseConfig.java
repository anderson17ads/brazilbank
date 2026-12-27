package br.com.anderson17ads.brazilbank.infrastructure.config.account;

import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountService;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountService;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountService;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountService;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsService;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldService;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountService;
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
        return new CreateAccountService(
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
        return new ListAccountService(accountRepository);
    }

    @Bean
    public DepositAccountUseCase depositAccountUseCase(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            UnitOfWork unitOfWork
    ) {
        return new DepositAccountService(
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
        return new WithdrawAccountService(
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
        return new CloseAccountService(accountRepository, checkAccountOwnerPolicy, unitOfWork);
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
        return new PayDailyYieldService(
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
        return new ListYieldEligibleAccountsService(accountRepository);
    }
}
