package br.com.anderson17ads.brazilbank.domain.account.policy;

import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;

/**
 * Decides where the number of a new account comes from: the next value of the account number sequence.
 * The format and the check digit belong to AccountNumber.
 */
public class AccountNumberPolicy {
    private final AccountRepository accountRepository;

    public AccountNumberPolicy(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    public AccountNumber generate() {
        return AccountNumber.fromSequence(accountRepository.nextAccountNumber());
    }
}
