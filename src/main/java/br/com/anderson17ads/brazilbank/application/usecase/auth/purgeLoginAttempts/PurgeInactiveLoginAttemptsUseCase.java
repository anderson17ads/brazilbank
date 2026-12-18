package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts;

public interface PurgeInactiveLoginAttemptsUseCase {
    /**
     * Deletes one batch of login attempts that are neither locked nor counting failures.
     *
     * @return how many were deleted; fewer than {@code limit} means there are no more
     */
    int execute(int limit);
}
