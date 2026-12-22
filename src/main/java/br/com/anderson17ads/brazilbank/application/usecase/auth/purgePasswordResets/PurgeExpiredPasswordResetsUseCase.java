package br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets;

public interface PurgeExpiredPasswordResetsUseCase {
    /**
     * Deletes one batch of password resets that expired.
     *
     * @return how many were deleted; fewer than {@code limit} means there are no more
     */
    int execute(int limit);
}
