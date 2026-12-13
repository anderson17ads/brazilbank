package br.com.anderson17ads.brazilbank.infrastructure.config.transfer;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transfer.JpaTransferRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transfer.JpaTransferRepositoryAdapter;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransferRepositoryConfig {
    @Bean
    public TransferRepository transferRepository(JpaTransferRepository jpaTransferRepository) {
        return new JpaTransferRepositoryAdapter(jpaTransferRepository);
    }
}
