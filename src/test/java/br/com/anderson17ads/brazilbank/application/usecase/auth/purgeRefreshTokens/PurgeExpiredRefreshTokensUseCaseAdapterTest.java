package br.com.anderson17ads.brazilbank.application.usecase.auth.purgeRefreshTokens;

import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PurgeExpiredRefreshTokensUseCaseAdapterTest {

    @Test
    void shouldDeleteOneBatchOfTokensWhoseSessionEnded() {
        // given
        RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
        when(repository.deleteExpired(any(LocalDateTime.class), eq(1000))).thenReturn(42);

        // when
        int deleted = new PurgeExpiredRefreshTokensUseCaseAdapter(repository).execute(1000);

        // then
        assertThat(deleted).isEqualTo(42);
    }
}
