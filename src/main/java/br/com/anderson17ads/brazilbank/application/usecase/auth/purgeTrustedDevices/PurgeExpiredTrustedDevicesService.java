package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices;

import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;

import java.time.LocalDateTime;

/**
 * Every login without a device token leaves a device. A device not used for a while is forgotten: its token works
 * like none at all, so the row can go.
 */
public class PurgeExpiredTrustedDevicesService implements PurgeExpiredTrustedDevicesUseCase {
    private final TrustedDeviceRepository trustedDeviceRepository;

    public PurgeExpiredTrustedDevicesService(TrustedDeviceRepository trustedDeviceRepository) {
        this.trustedDeviceRepository = trustedDeviceRepository;
    }

    @Override
    public int execute(int limit) {
        return trustedDeviceRepository.deleteExpired(LocalDateTime.now(), limit);
    }
}
