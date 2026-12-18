package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts;

import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;

import java.time.LocalDateTime;

/**
 * Someone trying many e-mails leaves one row per e-mail. An inactive row changes nothing (an e-mail without a row
 * behaves the same), so it can be deleted without weakening the limit of login attempts.
 */
public class PurgeInactiveLoginAttemptsUseCaseAdapter implements PurgeInactiveLoginAttemptsUseCase {
    private final LoginAttemptsRepository loginAttemptsRepository;

    public PurgeInactiveLoginAttemptsUseCaseAdapter(LoginAttemptsRepository loginAttemptsRepository) {
        this.loginAttemptsRepository = loginAttemptsRepository;
    }

    @Override
    public int execute(int limit) {
        return loginAttemptsRepository.deleteInactive(LocalDateTime.now(), limit);
    }
}
