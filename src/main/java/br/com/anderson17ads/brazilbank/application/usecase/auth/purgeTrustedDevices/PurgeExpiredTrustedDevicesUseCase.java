package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices;

public interface PurgeExpiredTrustedDevicesUseCase {
    /**
     * Deletes one batch of devices that are no longer trusted.
     *
     * @return how many were deleted; fewer than {@code limit} means there are no more
     */
    int execute(int limit);
}
