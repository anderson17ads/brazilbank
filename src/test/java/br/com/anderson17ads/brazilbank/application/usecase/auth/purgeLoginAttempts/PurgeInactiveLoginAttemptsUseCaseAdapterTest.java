package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeLoginAttempts;

import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurgeInactiveLoginAttemptsUseCaseAdapterTest {

    @Mock
    private LoginAttemptsRepository loginAttemptsRepository;

    @InjectMocks
    private PurgeInactiveLoginAttemptsUseCaseAdapter useCase;

    @Test
    void shouldDeleteTheAttemptsInactiveNow() {
        // given
        when(loginAttemptsRepository.deleteInactive(any(LocalDateTime.class), eq(1000))).thenReturn(3);

        // when
        int deleted = useCase.execute(1000);

        // then
        assertThat(deleted).isEqualTo(3);
        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(loginAttemptsRepository).deleteInactive(now.capture(), eq(1000));
        assertThat(now.getValue()).isBetween(LocalDateTime.now().minusMinutes(1), LocalDateTime.now());
    }
}
