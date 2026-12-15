package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.account;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaAccountEntity;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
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
        entity.setNumber("0000000001-8");
        entity.setBalance(new BigDecimal("10.00"));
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

    @Test
    void shouldRequestNewestFirstWithIdAsTieBreakerWhenListingByCustomer() {
        // given
        UUID customerId = UUID.randomUUID();
        JpaAccountEntity entity = new JpaAccountEntity();
        entity.setId(UUID.randomUUID());
        entity.setNumber("0000000001-8");
        entity.setBalance(new BigDecimal("10.00"));
        when(jpaAccountRepository.findByCustomerId(eq(customerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(entity), PageRequest.of(0, 2), 3));

        // when
        PageResult<Account> result = adapter.findByCustomerId(customerId, 0, 2);

        // then
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(jpaAccountRepository).findByCustomerId(eq(customerId), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        assertThat(result.getContent()).extracting(Account::getId).containsExactly(entity.getId());
        assertThat(result.getTotalPages()).isEqualTo(2);
    }
}
