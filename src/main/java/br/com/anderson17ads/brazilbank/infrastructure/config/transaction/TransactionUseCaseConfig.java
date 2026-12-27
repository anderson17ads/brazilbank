package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionService;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionService;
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
        return new ListTransactionService(checkAccountOwnerPolicy, transactionRepository);
    }

    @Bean
    public FindByIdTransactionUseCase findByIdTransactionUseCase(
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransactionRepository transactionRepository
    ) {
        return new FindByIdTransactionService(checkAccountOwnerPolicy, transactionRepository);
    }
}
