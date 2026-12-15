package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;

import java.util.UUID;

/**
 * A customer only reaches their own accounts. The account of someone else is reported as not found,
 * exactly like one that does not exist, so nobody can discover which accounts exist.
 *
 * Runs before the account is locked, so a request refused here never makes the real owner wait.
 * That is safe because an account never changes owner.
 */
public class CheckAccountOwnerPolicy {
    private final AccountRepository accountRepository;

    public CheckAccountOwnerPolicy(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public void validate(UUID accountId, UUID customerId) {
        if (!accountRepository.existsByIdAndCustomerId(accountId, customerId)) {
            throw new AccountNotFoundException(accountId);
        }
    }
}
