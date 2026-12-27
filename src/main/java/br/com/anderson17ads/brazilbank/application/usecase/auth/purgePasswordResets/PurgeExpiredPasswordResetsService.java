package br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets;

import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;

import java.time.LocalDateTime;

/**
 * An expired request works no more and no longer holds back a new one: a customer without a row behaves the same.
 */
public class PurgeExpiredPasswordResetsService implements PurgeExpiredPasswordResetsUseCase {
    private final PasswordResetRepository passwordResetRepository;

    public PurgeExpiredPasswordResetsService(PasswordResetRepository passwordResetRepository) {
        this.passwordResetRepository = passwordResetRepository;
    }

    @Override
    public int execute(int limit) {
        return passwordResetRepository.deleteExpired(LocalDateTime.now(), limit);
    }
}
