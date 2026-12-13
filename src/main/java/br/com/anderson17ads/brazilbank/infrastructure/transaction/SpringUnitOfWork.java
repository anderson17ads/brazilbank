package br.com.anderson17ads.brazilbank.infrastructure.transaction;

import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * UnitOfWork backed by a Spring database transaction: commits when the operation
 * returns, rolls back when it throws.
 */
public class SpringUnitOfWork implements UnitOfWork {
    private final TransactionTemplate transactionTemplate;

    public SpringUnitOfWork(TransactionTemplate transactionTemplate) {
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public <T> T execute(Supplier<T> operation) {
        return transactionTemplate.execute(status -> operation.get());
    }
}
