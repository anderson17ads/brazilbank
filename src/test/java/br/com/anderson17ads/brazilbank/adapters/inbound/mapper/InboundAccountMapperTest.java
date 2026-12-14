package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountResponse;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InboundAccountMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void shouldExposeTimestampsInSnakeCaseWhenSerializingAccountResponse() throws Exception {
        // given
        Account account = new Account(
                UUID.randomUUID(),
                AccountNumber.restore("3332ba32-a"),
                Money.of("500.00"),
                UUID.randomUUID(),
                AccountType.CHECKING,
                LocalDateTime.of(2025, 9, 30, 1, 7, 5),
                null,
                null,
                0L
        );

        // when
        AccountResponse response = InboundAccountMapper.toResponse(account);
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(response));

        // then
        assertThat(json.get("customer_id").asText()).isEqualTo(account.getCustomerId().toString());
        assertThat(json.get("created_at").asText()).isEqualTo("2025-09-30 01:07:05");
        assertThat(json.get("updated_at").isNull()).isTrue();
        assertThat(json.get("deleted_at").isNull()).isTrue();
    }
}
