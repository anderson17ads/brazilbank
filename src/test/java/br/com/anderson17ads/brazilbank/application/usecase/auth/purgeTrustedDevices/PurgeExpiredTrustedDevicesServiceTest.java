package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeTrustedDevices;

import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PurgeExpiredTrustedDevicesServiceTest {

    @Test
    void shouldDeleteOneBatchOfForgottenDevices() {
        // given
        TrustedDeviceRepository repository = mock(TrustedDeviceRepository.class);
        when(repository.deleteExpired(any(LocalDateTime.class), eq(1000))).thenReturn(42);

        // when
        int deleted = new PurgeExpiredTrustedDevicesService(repository).execute(1000);

        // then
        assertThat(deleted).isEqualTo(42);
    }
}
