package br.com.anderson17ads.brazilbank.adapters.outbound.repositories.transaction;

import br.com.anderson17ads.brazilbank.adapters.outbound.entities.JpaTransactionEntity;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionCursor;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
    void shouldAskForOneRowMoreThanThePageToKnowThereIsANextOne() {
        // given: page of 2, and 3 rows came
        JpaTransactionEntity first = entity();
        JpaTransactionEntity second = entity();
        when(jpaTransactionRepository.findNewest(ACCOUNT_ID.toString(), 3))
                .thenReturn(Arrays.asList(first, second, entity()));

        // when
        CursorPage<Transaction> page = adapter.findByAccountId(ACCOUNT_ID, 2);

        // then
        assertThat(page.getContent()).extracting(Transaction::getId).containsExactly(first.getId(), second.getId());
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    void shouldReadOlderThanTheCursorWhenOneIsGiven() {
        // given
        TransactionCursor cursor = TransactionCursor.of(LocalDateTime.of(2025, 9, 30, 1, 7, 5, 123456000), UUID.randomUUID());
        when(jpaTransactionRepository.findOlderThan(
                ACCOUNT_ID.toString(), cursor.getCreatedAt(), cursor.getId().toString(), 6
        )).thenReturn(Collections.singletonList(entity()));

        // when
        CursorPage<Transaction> page = adapter.findByAccountIdAfter(ACCOUNT_ID, cursor, 5);

        // then
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.hasNext()).isFalse();
    }

    private static JpaTransactionEntity entity() {
        JpaTransactionEntity entity = new JpaTransactionEntity();
        entity.setId(UUID.randomUUID());
        entity.setAccountId(ACCOUNT_ID);
        entity.setType(TransactionType.DEPOSIT);
        entity.setAmount(new BigDecimal("10.00"));
        entity.setBalanceAfter(new BigDecimal("10.00"));
        return entity;
    }
}
