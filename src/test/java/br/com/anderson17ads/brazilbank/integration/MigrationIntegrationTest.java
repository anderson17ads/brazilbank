package br.com.anderson17ads.brazilbank.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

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
        PostgreSQLContainer<?> postgres = PostgresContainer.getInstance();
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

    private void migrateTo(String version) {
        PostgreSQLContainer<?> postgres = PostgresContainer.getInstance();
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
