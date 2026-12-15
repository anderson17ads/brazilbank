package br.com.anderson17ads.brazilbank.infrastructure.config.transfer;

import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.findById.FindByIdTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.findById.FindByIdTransferUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.policy.CheckAccountOwnerPolicy;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionFactory;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.policy.CheckTransferParticipantPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransferUseCaseConfig {
    @Bean
    public CreateTransferUseCase createTransferUseCase(
            AccountRepository accountRepository,
            CheckAccountOwnerPolicy checkAccountOwnerPolicy,
            TransferRepository transferRepository,
            TransactionRepository transactionRepository,
            TransactionFactory transactionFactory,
            TransferEventOutbox transferEventOutbox,
            UnitOfWork unitOfWork
    ) {
        return new CreateTransferUseCaseAdapter(
                accountRepository,
                checkAccountOwnerPolicy,
                transferRepository,
                transactionRepository,
                transactionFactory,
                transferEventOutbox,
                unitOfWork
        );
    }

    @Bean
    public FindByIdTransferUseCase findByIdTransferUseCase(
            TransferRepository transferRepository,
            CheckTransferParticipantPolicy checkTransferParticipantPolicy
    ) {
        return new FindByIdTransferUseCaseAdapter(transferRepository, checkTransferParticipantPolicy);
    }
}
