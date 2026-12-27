package br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetPasswordResetEmailBacklogUseCaseAdapterTest {

    @Mock
    private PasswordResetEmailQueue passwordResetEmailQueue;

    @InjectMocks
    private GetPasswordResetEmailBacklogUseCaseAdapter useCase;

    @Test
    void shouldTellHowLongTheOldestEmailHasBeenWaiting() {
        // given
        when(passwordResetEmailQueue.oldestWaitingSince(any()))
                .thenReturn(Optional.of(LocalDateTime.now().minusMinutes(3)));

        // when
        Duration age = useCase.execute();

        // then
        assertThat(age).isBetween(Duration.ofMinutes(3), Duration.ofMinutes(3).plusSeconds(5));
    }

    @Test
    void shouldBeZeroWhenNoEmailIsWaiting() {
        when(passwordResetEmailQueue.oldestWaitingSince(any())).thenReturn(Optional.empty());

        assertThat(useCase.execute()).isZero();
    }
}
