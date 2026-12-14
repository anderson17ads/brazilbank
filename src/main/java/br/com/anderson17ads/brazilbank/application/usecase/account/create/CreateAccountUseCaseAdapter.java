package br.com.anderson17ads.brazilbank.application.usecase.account.create;

import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.policy.AccountNumberPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.MaxAccountsPerCustomerPolicy;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.shared.Money;

public class CreateAccountUseCaseAdapter implements CreateAccountUseCase {
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AccountNumberPolicy accountNumberPolicy;
    private final CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy;
    private final MaxAccountsPerCustomerPolicy maxAccountsPerCustomerPolicy;
    private final UnitOfWork unitOfWork;

    public CreateAccountUseCaseAdapter(
            AccountRepository accountRepository,
            CustomerRepository customerRepository,
            AccountNumberPolicy accountNumberPolicy,
            CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy,
            MaxAccountsPerCustomerPolicy maxAccountsPerCustomerPolicy,
            UnitOfWork unitOfWork
    ) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.accountNumberPolicy = accountNumberPolicy;
        this.checkCustomerExistsByUuidPolicy = checkCustomerExistsByUuidPolicy;
        this.maxAccountsPerCustomerPolicy = maxAccountsPerCustomerPolicy;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public Account execute(CreateAccountCommand command) {
        Money initialBalance = Money.of(command.getBalance());
        return unitOfWork.execute(() -> open(command, initialBalance));
    }

    private Account open(CreateAccountCommand command, Money initialBalance) {
        // Serializes account openings for the same customer: without it, simultaneous
        // requests all count the same accounts and all pass MaxAccountsPerCustomerPolicy.
        customerRepository.lockById(command.getCustomerId());

        checkCustomerExistsByUuidPolicy.validate(command.getCustomerId());
        maxAccountsPerCustomerPolicy.validate(command.getCustomerId());

        AccountNumber number = accountNumberPolicy.generate();

        Account account = new Account(
                number,
                initialBalance,
                command.getCustomerId(),
                command.getType()
        );

        return accountRepository.save(account);
    }
}
