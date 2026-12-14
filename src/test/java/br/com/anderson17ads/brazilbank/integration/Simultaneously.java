package br.com.anderson17ads.brazilbank.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

/**
 * Runs operations at the same moment, each in its own thread, to provoke race conditions.
 */
final class Simultaneously {
    private static final int TIMEOUT_SECONDS = 60;

    private Simultaneously() {
    }

    /**
     * @param operation builds the operation of each thread from its position (0 to times - 1)
     * @return what each operation returned, or the exception it threw, in the same order
     */
    static List<Object> run(int times, IntFunction<Callable<Object>> operation) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(times);
        CyclicBarrier startLine = new CyclicBarrier(times);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (int i = 0; i < times; i++) {
                Callable<Object> callable = operation.apply(i);
                futures.add(executor.submit(() -> {
                    startLine.await();
                    return resultOf(callable);
                }));
            }

            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private static Object resultOf(Callable<Object> callable) {
        try {
            return callable.call();
        } catch (Exception e) {
            return e;
        }
    }
}
