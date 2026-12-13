package br.com.anderson17ads.brazilbank.infrastructure.config.transaction;

import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransactionUseCaseConfig {
    @Bean
    public ListTransactionUseCase listTransactionUseCase(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository
    ) {
        return new ListTransactionUseCaseAdapter(accountRepository, transactionRepository);
    }

    @Bean
    public FindByIdTransactionUseCase findByIdTransactionUseCase(TransactionRepository transactionRepository) {
        return new FindByIdTransactionUseCaseAdapter(transactionRepository);
    }
}
