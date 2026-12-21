package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import net.logstash.logback.argument.StructuredArguments;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.util.function.IntUnaryOperator;

/**
 * A step that deletes old rows a batch at a time, until a batch comes back smaller than the limit.
 * Spring Batch calls {@link #execute} again while it answers CONTINUABLE, each call in its own database transaction:
 * deleting a million rows becomes a thousand short transactions, instead of one that locks the table for minutes.
 */
public class PurgeTasklet implements Tasklet {
    private static final Logger LOGGER = LoggerFactory.getLogger(PurgeTasklet.class);

    private final IntUnaryOperator purgeBatch;
    private final int batchSize;

    /**
     * @param purgeBatch deletes up to the given number of rows and returns how many it deleted (e.g. a use case)
     */
    public PurgeTasklet(IntUnaryOperator purgeBatch, int batchSize) {
        this.purgeBatch = purgeBatch;
        this.batchSize = batchSize;
    }

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        int deleted = purgeBatch.applyAsInt(batchSize);
        contribution.incrementWriteCount(deleted);
        if (deleted < batchSize) {
            LOGGER.info("Purge finished",
                    StructuredArguments.kv("step", chunkContext.getStepContext().getStepName()),
                    StructuredArguments.kv("deleted",
                            chunkContext.getStepContext().getStepExecution().getWriteCount() + deleted));
            return RepeatStatus.FINISHED;
        }
        return RepeatStatus.CONTINUABLE;
    }
}
