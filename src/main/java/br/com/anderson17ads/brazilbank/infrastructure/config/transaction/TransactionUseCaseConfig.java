package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransactionUseCaseConfig {
    @Bean
    public ListTransactionUseCase listTransactionUseCase(
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository
    ) {
        return new ListTransactionUseCaseAdapter(checkAccountOwnerPolicy, transactionRepository);
    }

    @Bean
    public FindByIdTransactionUseCase findByIdTransactionUseCase(
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository
    ) {
        return new FindByIdTransactionUseCaseAdapter(checkAccountOwnerPolicy, transactionRepository);
    }
}
