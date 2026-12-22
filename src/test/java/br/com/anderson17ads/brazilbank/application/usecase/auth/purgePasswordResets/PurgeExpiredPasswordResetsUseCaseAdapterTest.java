package br.com.anderson17ads.brazilbank.application.usecase.auth.purgePasswordResets;

import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurgeExpiredPasswordResetsUseCaseAdapterTest {

    @Mock
    private PasswordResetRepository passwordResetRepository;

    @InjectMocks
    private PurgeExpiredPasswordResetsUseCaseAdapter useCase;

    @Test
    void shouldDeleteOneBatchOfExpiredResetsWhenCalled() {
        // given
        when(passwordResetRepository.deleteExpired(any(LocalDateTime.class), eq(1000))).thenReturn(7);

        // when
        int deleted = useCase.execute(1000);

        // then
        assertThat(deleted).isEqualTo(7);
    }
}
