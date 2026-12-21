package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.domain.transaction.policy.EndOfDayBalancePolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransactionPolicyConfig {
    @Bean
    public EndOfDayBalancePolicy endOfDayBalancePolicy() {
        return new EndOfDayBalancePolicy();
    }
}
