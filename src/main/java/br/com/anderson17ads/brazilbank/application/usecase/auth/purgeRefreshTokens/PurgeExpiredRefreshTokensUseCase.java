package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens;

public interface PurgeExpiredRefreshTokensUseCase {
    /**
     * Deletes one batch of refresh tokens whose session ended.
     *
     * @return how many were deleted; fewer than {@code limit} means there are no more
     */
    int execute(int limit);
}
