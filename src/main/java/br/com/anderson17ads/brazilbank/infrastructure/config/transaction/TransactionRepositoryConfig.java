package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction.JpaTransactionRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction.JpaTransactionRepositoryAdapter;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransactionRepositoryConfig {
    @Bean
    public TransactionRepository transactionRepository(JpaTransactionRepository jpaTransactionRepository) {
        return new JpaTransactionRepositoryAdapter(jpaTransactionRepository);
    }
}
