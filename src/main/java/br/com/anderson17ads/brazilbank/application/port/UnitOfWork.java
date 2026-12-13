package br.com.anderson17ads.brazilbank.application.port;

import java.util.function.Supplier;

/**
 * Runs an operation atomically: either every change inside it is persisted, or none is.
 * Use cases that change more than one aggregate (e.g. account + transaction) must use it.
 * The implementation lives in infrastructure, keeping the application free of Spring.
 */
public interface UnitOfWork {
    <T> T execute(Supplier<T> operation);
}
