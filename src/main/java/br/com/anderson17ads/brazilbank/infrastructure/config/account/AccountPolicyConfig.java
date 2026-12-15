package br.com.anderson17ads.brazilbank.infrastructure.config.account;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.policy.AccountNumberPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.MaxAccountsPerCustomerPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AccountPolicyConfig {
    @Bean
    public AccountNumberPolicy accountNumberPolicy(AccountRepository accountRepository) {
        return new AccountNumberPolicy(accountRepository);
    }

    @Bean
    public CheckAccountOwnerPolicy checkAccountOwnerPolicy(AccountRepository accountRepository) {
        return new CheckAccountOwnerPolicy(accountRepository);
    }

    @Bean
    public MaxAccountsPerCustomerPolicy maxAccountsPerCustomerPolicy(
            AccountRepository accountRepository
    ) {
        return new MaxAccountsPerCustomerPolicy(accountRepository);
    }
}
