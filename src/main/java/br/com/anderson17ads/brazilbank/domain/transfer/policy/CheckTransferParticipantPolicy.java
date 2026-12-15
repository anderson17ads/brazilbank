package br.com.anderson17ads.brazilbank.domain.transfer.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.exception.TransferNotFoundException;

import java.util.UUID;

/**
 * Only who sent or received the money sees the transfer. To anyone else, it does not exist.
 */
public class CheckTransferParticipantPolicy {
    private final AccountRepository accountRepository;

    public CheckTransferParticipantPolicy(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public void validate(Transfer transfer, UUID customerId) {
        boolean participates = accountRepository.existsByIdAndCustomerId(transfer.getSourceAccountId(), customerId)
                || accountRepository.existsByIdAndCustomerId(transfer.getTargetAccountId(), customerId);

        if (!participates) {
            throw new TransferNotFoundException(transfer.getId());
        }
    }
}
