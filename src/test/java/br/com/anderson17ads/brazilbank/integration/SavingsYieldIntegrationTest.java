package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.adapters.inbound.batch.InterruptedJobRecovery;
import br.com.anderson17ads.brazilbank.adapters.inbound.batch.SavingsYieldJobLauncher;
import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.EntityExchangeResult;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The savings yield job against the real database: which accounts earn, and how the job behaves when it runs twice,
 * on two instances at once, or after a failure in the middle.
 * The rate is the one in application.yml (0.0001663 a day): 1000.00 earns 0.16, 10.00 earns nothing.
 */
class SavingsYieldIntegrationTest extends IntegrationTest {

    private static final LocalDate YESTERDAY = LocalDate.now().minusDays(1);
    private static final LocalDateTime THREE_DAYS_AGO = LocalDateTime.now().minusDays(3);
    private static final String FAILING_TRIGGER = "DROP TRIGGER IF EXISTS fail_yield ON transactions;"
            + " DROP FUNCTION IF EXISTS fail_yield()";

    private final AtomicInteger accountNumbers = new AtomicInteger();

    @Autowired
    private SavingsYieldJobLauncher savingsYieldJobLauncher;

    @Autowired
    private InterruptedJobRecovery interruptedJobRecovery;

    @Autowired
    private DepositAccountUseCase depositAccountUseCase;

    private UUID customerId;

    @BeforeEach
    void givenOneCustomer() {
        customerId = givenCustomer();
    }

    @AfterEach
    void removeFailingTrigger() {
        jdbcTemplate.execute(FAILING_TRIGGER);
    }

    @Test
    void shouldPayOnlyOpenSavingsAccountsThatExistedOnTheDayAndEarnAtLeastOneCent() {
        // given
        UUID savings = givenAccount("SAVINGS", "1000.00", THREE_DAYS_AGO);
        UUID checking = givenAccount("CHECKING", "1000.00", THREE_DAYS_AGO);
        UUID smallSavings = givenAccount("SAVINGS", "10.00", THREE_DAYS_AGO);
        UUID openedToday = givenAccount("SAVINGS", "1000.00", LocalDateTime.now());
        UUID closed = givenAccount("SAVINGS", "0.00", THREE_DAYS_AGO);
        jdbcTemplate.update("UPDATE accounts SET deleted_at = ? WHERE id = ?", THREE_DAYS_AGO, closed);

        // when
        BatchStatus status = savingsYieldJobLauncher.launch(YESTERDAY);

        // then
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        assertThat(balanceOf(savings).getAmount()).isEqualByComparingTo("1000.16");
        assertThat(balanceOf(checking).getAmount()).isEqualByComparingTo("1000.00");
        assertThat(balanceOf(smallSavings).getAmount()).isEqualByComparingTo("10.00");
        assertThat(balanceOf(openedToday).getAmount()).isEqualByComparingTo("1000.00");
        assertThat(yieldsOf(savings)).isEqualTo(1);
        assertThat(count("transactions")).isEqualTo(1);
    }

    @Test
    void shouldEarnOnTheBalanceAtTheEndOfTheDayAndNotOnADepositMadeAfterIt() {
        // given 1000.00 at the end of yesterday, and a deposit this morning, before the job ran
        UUID savings = givenAccount("SAVINGS", "1000.00", THREE_DAYS_AGO);
        depositAccountUseCase.execute(
                new DepositAccountCommand(customerId, savings, new BigDecimal("9000.00"), UUID.randomUUID())
        );

        // when
        savingsYieldJobLauncher.launch(YESTERDAY);

        // then yesterday earned on 1000.00 (0.16), not on 10000.00 (1.66)
        assertThat(balanceOf(savings).getAmount()).isEqualByComparingTo("10000.16");
    }

    @Test
    void shouldShowTheYieldInTheStatementWithTheDayItRefersTo() {
        // given
        UUID savings = givenAccount("SAVINGS", "1000.00", THREE_DAYS_AGO);

        // when
        savingsYieldJobLauncher.launch(YESTERDAY);

        // then
        EntityExchangeResult<JsonNode> response = loggedInAs(customerId)
                .get().uri("/accounts/{id}/transactions", savings).exchange().returnResult(JsonNode.class);
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
        JsonNode yield = response.getResponseBody().path("content").path(0);
        assertThat(yield.path("type").asString()).isEqualTo("YIELD");
        assertThat(yield.path("amount").decimalValue()).isEqualByComparingTo("0.16");
        assertThat(yield.path("balance_after").decimalValue()).isEqualByComparingTo("1000.16");
        assertThat(yield.path("yield_date").asString()).isEqualTo(YESTERDAY.toString());
    }

    @Test
    void shouldNotPayAgainWhenTheSameDayIsLaunchedTwice() {
        // given
        UUID savings = givenAccount("SAVINGS", "1000.00", THREE_DAYS_AGO);
        savingsYieldJobLauncher.launch(YESTERDAY);

        // when
        BatchStatus status = savingsYieldJobLauncher.launch(YESTERDAY);

        // then
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        assertThat(balanceOf(savings).getAmount()).isEqualByComparingTo("1000.16");
        assertThat(yieldsOf(savings)).isEqualTo(1);
    }

    @Test
    void shouldNotPayAgainWhenTheAccountAlreadyHasTheYieldOfTheDay() {
        // given a yield recorded for the day without a finished run (e.g. a run whose history was lost)
        UUID savings = givenAccount("SAVINGS", "1000.16", THREE_DAYS_AGO);
        jdbcTemplate.update("INSERT INTO transactions (id, account_id, type, amount, balance_after, created_at, yield_date)"
                + " VALUES (?, ?, 'YIELD', 0.16, 1000.16, now(), ?)", UUID.randomUUID(), savings, YESTERDAY);

        // when
        BatchStatus status = savingsYieldJobLauncher.launch(YESTERDAY);

        // then
        assertThat(status).isEqualTo(BatchStatus.COMPLETED);
        assertThat(balanceOf(savings).getAmount()).isEqualByComparingTo("1000.16");
        assertThat(yieldsOf(savings)).isEqualTo(1);
    }

    @Test
    void shouldPayEachAccountOnceWhenTwoInstancesLaunchTheSameDayAtTheSameTime() throws Exception {
        // given
        List<UUID> accounts = givenSavingsAccounts(30);

        // when
        List<Object> results = Simultaneously.run(2, i -> () -> savingsYieldJobLauncher.launch(YESTERDAY));

        // then
        assertThat(results).contains(BatchStatus.COMPLETED);
        assertThat(completedRuns()).isEqualTo(1);
        for (UUID account : accounts) {
            assertThat(balanceOf(account).getAmount()).isEqualByComparingTo("1000.16");
            assertThat(yieldsOf(account)).isEqualTo(1);
        }
    }

    @Test
    void shouldContinueFromTheLastCommittedChunkWhenRestartedAfterAFailure() {
        // given 250 accounts (chunks of 100), and the 151st fails: the 2nd chunk is undone, the 1st stays
        givenSavingsAccounts(250);
        UUID failing = accountIdsInReadOrder().get(150);
        givenYieldFailsFor(failing);

        // when
        BatchStatus firstRun = savingsYieldJobLauncher.launch(YESTERDAY);

        // then
        assertThat(firstRun).isEqualTo(BatchStatus.FAILED);
        assertThat(count("transactions")).isEqualTo(100);

        // when the problem is fixed and the day is launched again
        jdbcTemplate.execute(FAILING_TRIGGER);
        BatchStatus restart = savingsYieldJobLauncher.launch(YESTERDAY);

        // then it reads only the 150 accounts not committed yet, and every account earned exactly once
        assertThat(restart).isEqualTo(BatchStatus.COMPLETED);
        assertThat(readCountOfLastRun()).isEqualTo(150);
        assertThat(count("transactions")).isEqualTo(250);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM accounts WHERE balance <> 1000.16", Integer.class)).isZero();
    }

    @Test
    void shouldContinueADayThatFailedBeforeTheSpringBatchUpgradeFromItsLastCommittedChunk() {
        // given a day that failed after the 1st chunk, with the execution context exactly as Spring Batch 4 and 5 wrote
        // it (Jackson 2: the type of the map in "@class"), with the reader stopped after the 100th account
        givenSavingsAccounts(250);
        givenYieldFailsFor(accountIdsInReadOrder().get(150));
        savingsYieldJobLauncher.launch(YESTERDAY);
        jdbcTemplate.execute(FAILING_TRIGGER);
        jdbcTemplate.update("UPDATE batch_step_execution_context SET serialized_context = NULL, short_context ="
                + " '{\"@class\":\"java.util.HashMap\",\"batch.version\":\"5.2.6\","
                + "\"batch.taskletType\":\"org.springframework.batch.core.step.item.ChunkOrientedTasklet\","
                + "\"batch.stepType\":\"org.springframework.batch.core.step.tasklet.TaskletStep\","
                + "\"lastReadId\":\"' || ? || '\"}'", accountIdsInReadOrder().get(99).toString());
        jdbcTemplate.update("UPDATE batch_job_execution_context SET serialized_context = NULL,"
                + " short_context = '{\"@class\":\"java.util.HashMap\",\"batch.version\":\"5.2.6\"}'");

        // when
        BatchStatus restart = savingsYieldJobLauncher.launch(YESTERDAY);

        // then the reader starts after the 1st chunk, read from the old context, and every account earned once
        assertThat(restart).isEqualTo(BatchStatus.COMPLETED);
        assertThat(readCountOfLastRun()).isEqualTo(150);
        assertThat(count("transactions")).isEqualTo(250);
    }

    @Test
    void shouldRestartARunWhoseProcessDiedOnceItIsMarkedFailed() {
        // given a run that committed the 1st chunk of 100 and then its process died (left STARTED, quiet for 1 hour)
        givenSavingsAccounts(250);
        givenRunInterruptedAfterTheFirstChunk(LocalDateTime.now().minusHours(1));

        // then Spring Batch thinks it is still running and refuses the day
        assertThat(savingsYieldJobLauncher.launch(YESTERDAY)).isEqualTo(BatchStatus.STARTED);

        // when
        int recovered = interruptedJobRecovery.markInterruptedRunsAsFailed();
        BatchStatus restart = savingsYieldJobLauncher.launch(YESTERDAY);

        // then the restart continues after the 1st chunk, and every account earned exactly once
        assertThat(recovered).isEqualTo(1);
        assertThat(restart).isEqualTo(BatchStatus.COMPLETED);
        assertThat(readCountOfLastRun()).isEqualTo(150);
        assertThat(count("transactions")).isEqualTo(250);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM accounts WHERE balance <> 1000.16", Integer.class)).isZero();
    }

    @Test
    void shouldLeaveAloneARunThatIsStillWorking() {
        // given a run whose step committed a chunk a moment ago (e.g. in another instance)
        givenSavingsAccounts(250);
        givenRunInterruptedAfterTheFirstChunk(LocalDateTime.now());

        // when
        int recovered = interruptedJobRecovery.markInterruptedRunsAsFailed();

        // then
        assertThat(recovered).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM batch_job_execution", String.class)).isEqualTo("STARTED");
    }

    @Test
    void shouldPayTheMissedDaysInOrderUpToYesterday() {
        // given the last day paid was 4 days ago (e.g. the application was down)
        UUID savings = givenAccount("SAVINGS", "1000.00", LocalDateTime.now().minusDays(10));
        savingsYieldJobLauncher.launch(LocalDate.now().minusDays(4));

        // when
        savingsYieldJobLauncher.launchPending(LocalDate.now());

        // then each day earned on the balance of the day before, yield included
        assertThat(yieldDatesOf(savings)).containsExactly(
                LocalDate.now().minusDays(4), LocalDate.now().minusDays(3),
                LocalDate.now().minusDays(2), YESTERDAY
        );
        assertThat(balanceOf(savings).getAmount()).isEqualByComparingTo("1000.64");
    }

    @Test
    void shouldStopAtTheFailedDaySoNoDayIsSkipped() {
        // given
        UUID savings = givenAccount("SAVINGS", "1000.00", LocalDateTime.now().minusDays(10));
        savingsYieldJobLauncher.launch(LocalDate.now().minusDays(3));
        givenYieldFailsFor(savings);

        // when
        savingsYieldJobLauncher.launchPending(LocalDate.now());

        // then two days ago failed, and yesterday was not even started
        assertThat(yieldDatesOf(savings)).containsExactly(LocalDate.now().minusDays(3));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM batch_job_execution", Integer.class)).isEqualTo(2);

        // when the problem is fixed, the next run pays both, in order
        jdbcTemplate.execute(FAILING_TRIGGER);
        savingsYieldJobLauncher.launchPending(LocalDate.now());

        // then
        assertThat(yieldDatesOf(savings)).containsExactly(
                LocalDate.now().minusDays(3), LocalDate.now().minusDays(2), YESTERDAY
        );
    }

    private UUID givenAccount(String type, String balance, LocalDateTime createdAt) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO accounts (id, number, balance, customer_id, type, created_at, version)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 0)",
                id, String.format("%010d-0", accountNumbers.incrementAndGet()), new BigDecimal(balance),
                customerId, type, createdAt
        );
        return id;
    }

    /**
     * Inserted directly: the limit of 3 accounts per customer is a rule of the API, not of the job.
     */
    private List<UUID> givenSavingsAccounts(int quantity) {
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < quantity; i++) {
            ids.add(givenAccount("SAVINGS", "1000.00", THREE_DAYS_AGO));
        }
        return ids;
    }

    /**
     * The database rejects the yield of that account, like an unexpected error would.
     */
    private void givenYieldFailsFor(UUID accountId) {
        jdbcTemplate.execute("CREATE FUNCTION fail_yield() RETURNS trigger AS $$ BEGIN"
                + " IF NEW.account_id = '" + accountId + "' THEN RAISE EXCEPTION 'Simulated failure'; END IF;"
                + " RETURN NEW; END $$ LANGUAGE plpgsql");
        jdbcTemplate.execute("CREATE TRIGGER fail_yield BEFORE INSERT ON transactions"
                + " FOR EACH ROW EXECUTE FUNCTION fail_yield()");
    }

    /**
     * Runs the day until the 151st account fails (the 1st chunk is committed), then rewrites the history as a process
     * that died would leave it: STARTED, no end, last written at {@code lastWritten}.
     */
    private void givenRunInterruptedAfterTheFirstChunk(LocalDateTime lastWritten) {
        givenYieldFailsFor(accountIdsInReadOrder().get(150));
        savingsYieldJobLauncher.launch(YESTERDAY);
        jdbcTemplate.execute(FAILING_TRIGGER);
        jdbcTemplate.update("UPDATE batch_job_execution SET status = 'STARTED', exit_code = 'UNKNOWN', end_time = NULL,"
                + " last_updated = ?", lastWritten);
        jdbcTemplate.update("UPDATE batch_step_execution SET status = 'STARTED', exit_code = 'EXECUTING',"
                + " end_time = NULL, last_updated = ?", lastWritten);
    }

    private List<UUID> accountIdsInReadOrder() {
        return jdbcTemplate.queryForList("SELECT id FROM accounts ORDER BY id", UUID.class);
    }

    private int yieldsOf(UUID accountId) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM transactions WHERE account_id = ? AND type = 'YIELD'", Integer.class, accountId
        );
    }

    private List<LocalDate> yieldDatesOf(UUID accountId) {
        List<Date> dates = jdbcTemplate.queryForList(
                "SELECT yield_date FROM transactions WHERE account_id = ? ORDER BY yield_date", Date.class, accountId
        );
        List<LocalDate> result = new ArrayList<>();
        for (Date date : dates) {
            result.add(date.toLocalDate());
        }
        return result;
    }

    private int completedRuns() {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM batch_job_execution WHERE status = 'COMPLETED'", Integer.class
        );
    }

    private int readCountOfLastRun() {
        return jdbcTemplate.queryForObject(
                "SELECT read_count FROM batch_step_execution ORDER BY step_execution_id DESC LIMIT 1", Integer.class
        );
    }
}
