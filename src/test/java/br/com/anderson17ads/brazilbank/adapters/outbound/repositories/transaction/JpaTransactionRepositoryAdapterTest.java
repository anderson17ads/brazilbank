package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaTransactionRepositoryAdapterTest {

    private static final UUID ACCOUNT_ID = UUID.randomUUID();

    @Mock
    private JpaTransactionRepository jpaTransactionRepository;

    private JpaTransactionRepositoryAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new JpaTransactionRepositoryAdapter(jpaTransactionRepository);
    }

    @Test
    void shouldRequestNewestFirstWithIdAsTieBreakerWhenListingByAccount() {
        // given
        JpaTransactionEntity entity = new JpaTransactionEntity();
        entity.setId(UUID.randomUUID());
        entity.setAccountId(ACCOUNT_ID);
        entity.setType(TransactionType.DEPOSIT);
        entity.setAmount(new BigDecimal("10.00"));
        entity.setBalanceAfter(new BigDecimal("10.00"));
        when(jpaTransactionRepository.findByAccountId(eq(ACCOUNT_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.singletonList(entity), PageRequest.of(1, 5), 6));

        // when
        PageResult<Transaction> result = adapter.findByAccountId(ACCOUNT_ID, 1, 5);

        // then
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(jpaTransactionRepository).findByAccountId(eq(ACCOUNT_ID), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        assertThat(result.getContent()).extracting(Transaction::getId).containsExactly(entity.getId());
        assertThat(result.getTotalElements()).isEqualTo(6);
        assertThat(result.getTotalPages()).isEqualTo(2);
    }
}
