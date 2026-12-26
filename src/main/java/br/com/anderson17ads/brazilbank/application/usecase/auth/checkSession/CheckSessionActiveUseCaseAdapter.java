package br.com.anderson17ads.brazilbank.application.usecase.auth.checkSession;

import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;

import java.util.UUID;

/**
 * A session ends when its refresh tokens are revoked (logout, password change or reset, reuse of a refresh token):
 * from then on, its access tokens are refused too. Asked in every request, so the repository keeps the answer in a
 * cache (see infrastructure/config/auth).
 */
public class CheckSessionActiveUseCaseAdapter implements CheckSessionActiveUseCase {
    private final RefreshTokenRepository refreshTokenRepository;

    public CheckSessionActiveUseCaseAdapter(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public boolean execute(UUID sessionId) {
        return !refreshTokenRepository.isSessionRevoked(sessionId);
    }
}
