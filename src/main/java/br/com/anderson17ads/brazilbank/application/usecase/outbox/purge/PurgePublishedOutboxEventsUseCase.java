package br.com.anderson17ads.brazilbank.application.usecase.outbox.purge;

public interface PurgePublishedOutboxEventsUseCase {
    /**
     * Deletes one batch of events sent longer ago than the retention period.
     *
     * @return how many were deleted; fewer than {@code limit} means there are no more
     */
    int execute(int limit);
}
