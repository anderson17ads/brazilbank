package br.com.anderson17ads.brazilbank.infrastructure.transaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SpringUnitOfWorkTest {

    @Mock
    private PlatformTransactionManager transactionManager;

    private final TransactionStatus status = new SimpleTransactionStatus();

    private SpringUnitOfWork unitOfWork;

    @BeforeEach
    void setUp() {
        when(transactionManager.getTransaction(any())).thenReturn(status);
        unitOfWork = new SpringUnitOfWork(new TransactionTemplate(transactionManager));
    }

    @Test
    void shouldCommitAndReturnResultWhenOperationSucceeds() {
        // when
        String result = unitOfWork.execute(() -> "done");

        // then
        assertThat(result).isEqualTo("done");
        verify(transactionManager).commit(status);
        verify(transactionManager, never()).rollback(any());
    }

    @Test
    void shouldRollbackAndRethrowWhenOperationFails() {
        // given
        IllegalStateException failure = new IllegalStateException("boom");

        // when / then
        assertThatThrownBy(() -> unitOfWork.execute(() -> {
            throw failure;
        })).isSameAs(failure);

        verify(transactionManager).rollback(status);
        verify(transactionManager, never()).commit(any());
    }
}
