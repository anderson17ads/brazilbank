package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.JobInstance;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.scope.context.StepContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PurgeTaskletTest {

    private final StepExecution stepExecution = new StepExecution(1L, "purgeStep", new JobExecution(1L, new JobInstance(1L, "job"), new JobParameters()));
    private final List<Integer> limitsAsked = new ArrayList<>();

    @Test
    void shouldAskForAnotherBatchWhileTheBatchComesBackFull() {
        PurgeTasklet tasklet = new PurgeTasklet(this::deleteFull, 1000);
        StepContribution contribution = stepExecution.createStepContribution();

        RepeatStatus status = tasklet.execute(contribution, chunkContext());

        assertThat(status).isEqualTo(RepeatStatus.CONTINUABLE);
        assertThat(contribution.getWriteCount()).isEqualTo(1000);
        assertThat(limitsAsked).containsExactly(1000);
    }

    @Test
    void shouldFinishWhenTheBatchComesBackSmallerThanTheLimit() {
        PurgeTasklet tasklet = new PurgeTasklet(limit -> 0, 1000);
        StepContribution contribution = stepExecution.createStepContribution();

        RepeatStatus status = tasklet.execute(contribution, chunkContext());

        assertThat(status).isEqualTo(RepeatStatus.FINISHED);
        assertThat(contribution.getWriteCount()).isZero();
    }

    private int deleteFull(int limit) {
        limitsAsked.add(limit);
        return limit;
    }

    private ChunkContext chunkContext() {
        return new ChunkContext(new StepContext(stepExecution));
    }
}
