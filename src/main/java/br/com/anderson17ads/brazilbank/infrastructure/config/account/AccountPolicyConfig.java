package br.com.anderson17ads.brazilbank.infrastructure.config.account;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.policy.AccountNumberPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.MaxAccountsPerCustomerPolicy;
import br.com.anderson17ads.brazilbank.domain.account.policy.SavingsYieldPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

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

    @Bean
    public SavingsYieldPolicy savingsYieldPolicy(@Value("${savings.yield.daily-rate}") BigDecimal dailyRate) {
        return new SavingsYieldPolicy(dailyRate);
    }
}
