package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransactionFactoryConfig {
    @Bean
    public TransactionFactory transactionFactory() {
        return new TransactionFactory();
    }
}
