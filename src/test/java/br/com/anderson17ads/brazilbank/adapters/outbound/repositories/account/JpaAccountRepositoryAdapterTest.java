package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaAccountRepositoryAdapterTest {

    @Mock
    private JpaAccountRepository jpaAccountRepository;

    private JpaAccountRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaAccountRepositoryAdapter(jpaAccountRepository);
    }

    @Test
    void shouldReturnLockedAccountWhenIdExists() {
        // given
        UUID id = UUID.randomUUID();
        JpaAccountEntity entity = new JpaAccountEntity();
        entity.setId(id);
        when(jpaAccountRepository.findWithLockById(id)).thenReturn(Optional.of(entity));

        // when
        Optional<Account> result = adapter.findByIdWithLock(id);

        // then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(id);
    }

    @Test
    void shouldReturnEmptyWhenIdDoesNotExist() {
        // given
        UUID id = UUID.randomUUID();
        when(jpaAccountRepository.findWithLockById(id)).thenReturn(Optional.empty());

        // when
        Optional<Account> result = adapter.findByIdWithLock(id);

        // then
        assertThat(result).isEmpty();
    }
}
