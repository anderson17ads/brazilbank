package br.com.anderson17ads.brazilbank.infrastructure.config.transfer;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.policy.CheckTransferParticipantPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransferPolicyConfig {
    @Bean
    public CheckTransferParticipantPolicy checkTransferParticipantPolicy(AccountRepository accountRepository) {
        return new CheckTransferParticipantPolicy(accountRepository);
    }
}
