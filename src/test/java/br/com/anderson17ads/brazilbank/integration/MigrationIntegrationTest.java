package br.com.anderson17ads.brazilbank.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.DefaultJobKeyGenerator;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.util.DigestUtils;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Migrations that transform data, tested against a database that already has data: each test stops right
 * before the migration, inserts old rows and then applies it. Runs in its own schema, without Spring.
 */
@Tag("integration")
class MigrationIntegrationTest {

    private static final String SCHEMA = "migration_test";
    private static final UUID ACCOUNT_ID = UUID.randomUUID();
    private static final UUID OTHER_ACCOUNT_ID = UUID.randomUUID();

    private SingleConnectionDataSource dataSource;
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        PostgreSQLContainer postgres = PostgresContainer.getInstance();
        dataSource = new SingleConnectionDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), true
        );
        jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("CREATE SCHEMA " + SCHEMA);
        jdbcTemplate.execute("SET search_path TO " + SCHEMA);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
        dataSource.destroy();
    }

    @Test
    void shouldNormalizeExistingEmails() {
        // given
        migrateTo("14");
        insertCustomer(" Maria@Example.com ", "1");

        // when
        migrateTo("15");

        // then
        assertThat(jdbcTemplate.queryForList("SELECT email FROM customers", String.class))
                .containsExactly("maria@example.com");
    }

    @Test
    void shouldFailWithoutChangingAnythingWhenEmailsDifferOnlyByCase() {
        // given
        migrateTo("14");
        insertCustomer("Maria@example.com", "1");
        insertCustomer("maria@example.com", "2");

        // when / then
        assertThatThrownBy(() -> migrateTo("15"))
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("customers_email_unique");
        assertThat(jdbcTemplate.queryForList("SELECT email FROM customers", String.class))
                .containsExactlyInAnyOrder("Maria@example.com", "maria@example.com");
    }

    @Test
    void shouldRemoveCpfPunctuationAndKeepOtherDocuments() {
        // given
        migrateTo("15");
        insertCustomer("a@example.com", "529.982.247-25");
        insertCustomer("b@example.com", "123-456");

        // when
        migrateTo("16");

        // then
        assertThat(jdbcTemplate.queryForList("SELECT document FROM customers ORDER BY email", String.class))
                .containsExactly("52998224725", "123-456");
    }

    @Test
    void shouldGiveIdempotencyKeysToExistingOperations() {
        // given
        migrateTo("16");
        UUID customerId = insertCustomer("a@example.com", "1");
        insertAccount(ACCOUNT_ID, customerId, "0000000001-8");
        insertAccount(OTHER_ACCOUNT_ID, customerId, "0000000002-6");
        UUID transferId = insertTransfer();
        insertTransaction("DEPOSIT", null);
        insertTransaction("WITHDRAWAL", null);
        insertTransaction("TRANSFER_OUT", transferId);

        // when
        migrateTo("18");

        // then
        assertThat(countWhere("transfers", "idempotency_key = id")).isEqualTo(1);
        assertThat(countWhere("transactions", "transfer_id IS NULL AND idempotency_key = id")).isEqualTo(2);
        assertThat(countWhere("transactions", "transfer_id IS NOT NULL AND idempotency_key IS NULL")).isEqualTo(1);
    }

    @Test
    void shouldKeepTheJobHistoryReadableAfterUpgradingSpringBatch() {
        // given a yield day paid with Spring Batch 4: its parameters and its key in the 4.x format
        migrateTo("30");
        insertBatch4Run(1L, "savingsYieldJob", "yieldDate", "2026-12-10");
        jdbcTemplate.update("INSERT INTO BATCH_JOB_EXECUTION_PARAMS (JOB_EXECUTION_ID, TYPE_CD, KEY_NAME, LONG_VAL,"
                + " IDENTIFYING) VALUES (1, 'LONG', 'attempt', 3, 'N')");

        // when
        migrateTo("31");

        // then the type is a Java class name and the value stays, as Spring Batch 5 reads them
        assertThat(jdbcTemplate.queryForList("SELECT PARAMETER_NAME || '=' || PARAMETER_VALUE || ':' || PARAMETER_TYPE"
                + " FROM BATCH_JOB_EXECUTION_PARAMS ORDER BY PARAMETER_NAME", String.class))
                .containsExactly("attempt=3:java.lang.Long", "yieldDate=2026-12-10:java.lang.String");
        // and the key is the one Spring Batch 5 makes for the same day (DefaultJobKeyGenerator of 5.x)
        assertThat(jdbcTemplate.queryForObject("SELECT JOB_KEY FROM BATCH_JOB_INSTANCE", String.class))
                .isEqualTo(md5("yieldDate={value=2026-12-10, type=class java.lang.String, identifying=true};"));
        // and old steps were created when they started
        assertThat(countWhere("BATCH_STEP_EXECUTION", "CREATE_TIME = START_TIME")).isEqualTo(1);
    }

    @Test
    void shouldStopTheSpringBatchUpgradeWhenADateParameterExists() {
        // given
        migrateTo("30");
        insertBatch4Run(1L, "someJob", "day", "2026-12-10");
        jdbcTemplate.update("UPDATE BATCH_JOB_EXECUTION_PARAMS SET TYPE_CD = 'DATE', DATE_VAL = now()");

        // when / then: nothing is changed, so the history can be converted by hand
        assertThatThrownBy(() -> migrateTo("31"))
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("Job parameters of type DATE found");
        assertThat(countWhere("BATCH_JOB_EXECUTION_PARAMS", "TYPE_CD = 'DATE'")).isEqualTo(1);
    }

    @Test
    void shouldFindTheFinishedRunsAfterUpgradingToSpringBatch6() {
        // given a yield day paid before Spring Batch 6
        migrateTo("30");
        insertBatch4Run(1L, "savingsYieldJob", "yieldDate", "2026-12-10");

        // when
        migrateTo("32");

        // then the key is the one Spring Batch 6 makes for the same day: launching it again finds the finished run
        JobParameters sameDay = new JobParametersBuilder().addString("yieldDate", "2026-12-10").toJobParameters();
        assertThat(jdbcTemplate.queryForObject("SELECT JOB_KEY FROM BATCH_JOB_INSTANCE", String.class))
                .isEqualTo(new DefaultJobKeyGenerator().generateKey(sameDay));
        // and the sequence has its new name, keeping its value
        assertThat(jdbcTemplate.queryForObject("SELECT nextval('batch_job_instance_seq')", Long.class)).isEqualTo(1L);
    }

    @Test
    void shouldStopTheSpringBatch6UpgradeWhenAnIdentifyingParameterIsNotText() {
        // given
        migrateTo("30");
        insertBatch4Run(1L, "someJob", "day", "2026-12-10");
        migrateTo("31");
        jdbcTemplate.update("UPDATE BATCH_JOB_EXECUTION_PARAMS SET PARAMETER_TYPE = 'java.util.Date'");

        // when / then: nothing is changed, so the keys can be rebuilt by hand
        assertThatThrownBy(() -> migrateTo("32"))
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("Identifying job parameters of another type found");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM pg_class WHERE relname = 'batch_job_seq'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void shouldKeepTheExistingPasswordResetsAsAlreadySentWhenTheEmailsMoveToTheDatabase() {
        // given a code sent before the e-mails waited in the database (from the queue in memory)
        migrateTo("35");
        UUID customerId = insertCustomer("maria@example.com", "52998224725");
        jdbcTemplate.update("INSERT INTO password_resets (customer_id, code_hash, created_at, expires_at)"
                + " VALUES (?, '{bcrypt}hash', now(), now() + interval '15 minutes')", customerId);

        // when
        migrateTo("36");

        // then: delivered, so it is not sent again, and its code keeps working
        assertThat(jdbcTemplate.queryForMap("SELECT code_hash, delivery_attempts, next_delivery_at = created_at AS due,"
                + " delivered_at = created_at AS delivered FROM password_resets"))
                .containsEntry("code_hash", "{bcrypt}hash").containsEntry("delivery_attempts", 1)
                .containsEntry("due", true).containsEntry("delivered", true);
        // and the invariant holds from now on: no code without a try
        assertThatThrownBy(() -> jdbcTemplate.update("UPDATE password_resets SET delivery_attempts = 0"))
                .hasMessageContaining("password_resets_code_after_delivery_check");
    }

    private static String md5(String text) {
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
    }

    private void insertBatch4Run(long id, String jobName, String parameter, String value) {
        jdbcTemplate.update("INSERT INTO BATCH_JOB_INSTANCE (JOB_INSTANCE_ID, VERSION, JOB_NAME, JOB_KEY)"
                + " VALUES (?, 0, ?, md5(? || '=' || ? || ';'))", id, jobName, parameter, value);
        jdbcTemplate.update("INSERT INTO BATCH_JOB_EXECUTION (JOB_EXECUTION_ID, VERSION, JOB_INSTANCE_ID, CREATE_TIME,"
                + " START_TIME, END_TIME, STATUS, EXIT_CODE, LAST_UPDATED)"
                + " VALUES (?, 2, ?, now(), now(), now(), 'COMPLETED', 'COMPLETED', now())", id, id);
        jdbcTemplate.update("INSERT INTO BATCH_JOB_EXECUTION_PARAMS (JOB_EXECUTION_ID, TYPE_CD, KEY_NAME, STRING_VAL,"
                + " IDENTIFYING) VALUES (?, 'STRING', ?, ?, 'Y')", id, parameter, value);
        jdbcTemplate.update("INSERT INTO BATCH_STEP_EXECUTION (STEP_EXECUTION_ID, VERSION, STEP_NAME, JOB_EXECUTION_ID,"
                + " START_TIME, END_TIME, STATUS, LAST_UPDATED) VALUES (?, 3, 'step', ?, now() - interval '1 minute',"
                + " now(), 'COMPLETED', now())", id, id);
    }

    private void migrateTo(String version) {
        PostgreSQLContainer postgres = PostgresContainer.getInstance();
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas(SCHEMA)
                .target(version)
                .load()
                .migrate();
    }

    private UUID insertCustomer(String email, String document) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO customers (id, name, email, document, phone, birth_date, created_at) "
                + "VALUES (?, 'Maria Silva', ?, ?, '11987654321', '1990-05-15', now())", id, email, document);
        return id;
    }

    private void insertAccount(UUID id, UUID customerId, String number) {
        jdbcTemplate.update("INSERT INTO accounts (id, number, balance, customer_id, type, version, created_at) "
                + "VALUES (?, ?, 100, ?, 'CHECKING', 0, now())", id, number, customerId);
    }

    private UUID insertTransfer() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO transfers (id, source_account_id, target_account_id, amount, created_at) "
                + "VALUES (?, ?, ?, 5, now())", id, ACCOUNT_ID, OTHER_ACCOUNT_ID);
        return id;
    }

    private void insertTransaction(String type, UUID transferId) {
        jdbcTemplate.update("INSERT INTO transactions (id, account_id, type, amount, balance_after, created_at, transfer_id) "
                + "VALUES (?, ?, ?, 5, 100, now(), ?)", UUID.randomUUID(), ACCOUNT_ID, type, transferId);
    }

    private int countWhere(String table, String condition) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Integer.class);
    }
}
