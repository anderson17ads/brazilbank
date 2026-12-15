package br.com.anderson17ads.brazilbank.integration;

import br.com.anderson17ads.brazilbank.application.command.transfer.CreateTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.TransferEventOutbox;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.account.exception.InsufficientBalanceException;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import br.com.anderson17ads.brazilbank.domain.transfer.TransferCompletedEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.IllegalTransactionStateException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The promise of the outbox: there is an event if, and only if, there is a transfer.
 */
class TransferOutboxIntegrationTest extends IntegrationTest {

    @Autowired
    private CreateTransferUseCase createTransferUseCase;

    @Autowired
    private TransferEventOutbox transferEventOutbox;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID customerId;
    private UUID source;
    private UUID target;

    @BeforeEach
    void setUp() {
        customerId = givenCustomer();
        source = givenAccount(customerId, "100.00");
        target = givenAccount(customerId, "0.00");
    }

    @Test
    void shouldRecordTheEventWhenTransferIsMade() throws Exception {
        // when
        Transfer transfer = transfer("25.00");

        // then
        Map<String, Object> event = jdbcTemplate.queryForMap("SELECT type, payload FROM outbox_events");
        assertThat(event.get("type")).isEqualTo("transfer.completed");

        JsonNode payload = objectMapper.readTree((String) event.get("payload"));
        assertThat(payload.get("transfer_id").asText()).isEqualTo(transfer.getId().toString());
        assertThat(payload.get("source_account_id").asText()).isEqualTo(source.toString());
        assertThat(payload.get("target_account_id").asText()).isEqualTo(target.toString());
        assertThat(payload.get("amount").decimalValue()).isEqualByComparingTo("25.00");
        assertThat(LocalDateTime.parse(payload.get("occurred_at").asText())).isEqualTo(transfer.getCreatedAt());
    }

    @Test
    void shouldNotRecordTheEventWhenTransferIsRefused() {
        assertThatThrownBy(() -> transfer("100.01")).isInstanceOf(InsufficientBalanceException.class);

        assertThat(count("outbox_events")).isZero();
    }

    @Test
    void shouldUndoTheTransferWhenTheEventCannotBeRecorded() {
        // given
        jdbcTemplate.execute("ALTER TABLE outbox_events ADD CONSTRAINT refuse_everything CHECK (false)");

        try {
            // when / then
            assertThatThrownBy(() -> transfer("25.00")).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(balanceOf(source)).isEqualTo(Money.of("100.00"));
            assertThat(balanceOf(target)).isEqualTo(Money.ZERO);
            assertThat(count("transfers")).isZero();
            assertThat(count("transactions")).isZero();
        } finally {
            jdbcTemplate.execute("ALTER TABLE outbox_events DROP CONSTRAINT refuse_everything");
        }
    }

    @Test
    void shouldRefuseToRecordAnEventOutsideATransaction() {
        // given
        Transfer transfer = new Transfer(source, target, Money.of("25.00"), UUID.randomUUID());

        // when / then
        assertThatThrownBy(() -> transferEventOutbox.add(TransferCompletedEvent.of(transfer)))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThat(count("outbox_events")).isZero();
    }

    private Transfer transfer(String amount) {
        return createTransferUseCase.execute(
                new CreateTransferCommand(customerId, source, target, new BigDecimal(amount), UUID.randomUUID())
        );
    }
}
