package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens;

import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;

import java.time.LocalDateTime;

/**
 * Every login and every refresh leaves a row. Once the session ended, none of its tokens works again, and a reuse
 * can no longer be noticed (an expired token is refused anyway): the rows can go.
 */
public class PurgeExpiredRefreshTokensUseCaseAdapter implements PurgeExpiredRefreshTokensUseCase {
    private final RefreshTokenRepository refreshTokenRepository;

    public PurgeExpiredRefreshTokensUseCaseAdapter(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public int execute(int limit) {
        return refreshTokenRepository.deleteExpired(LocalDateTime.now(), limit);
    }
}
