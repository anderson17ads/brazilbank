package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.credential;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaLoginAttemptsEntity;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaLoginAttemptsRepositoryAdapterTest {

    private static final Email EMAIL = Email.of("maria.silva@example.com");

    @Mock
    private JpaLoginAttemptsRepository jpaLoginAttemptsRepository;

    @InjectMocks
    private JpaLoginAttemptsRepositoryAdapter adapter;

    @Test
    void shouldInsertAgainWhenTheCleanupDeletedTheRowBeforeTheLock() {
        // given the row existed (insert did nothing) and the cleanup deleted it before the lock
        JpaLoginAttemptsEntity entity = new JpaLoginAttemptsEntity();
        entity.setFailedCount(0);
        when(jpaLoginAttemptsRepository.findWithLockByEmailHash(anyString()))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(entity));

        // when
        LoginAttempts attempts = adapter.lockByEmail(EMAIL);

        // then
        assertThat(attempts.isInactiveAt(LocalDateTime.now())).isTrue();
        verify(jpaLoginAttemptsRepository, times(2)).insertIfAbsent(anyString());
    }

    @Test
    void shouldGiveUpAfterThreeTries() {
        when(jpaLoginAttemptsRepository.findWithLockByEmailHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapter.lockByEmail(EMAIL)).isInstanceOf(IllegalStateException.class);
        verify(jpaLoginAttemptsRepository, times(3)).insertIfAbsent(anyString());
    }

    @Test
    void shouldDeleteRowsWhoseFailuresStartedBeforeTheWindow() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 18, 3, 15, 0);
        when(jpaLoginAttemptsRepository.deleteInactive(now, now.minusMinutes(15), 1000)).thenReturn(7);

        assertThat(adapter.deleteInactive(now, 1000)).isEqualTo(7);
    }
}
