package br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerResponseTest {

    private final ObjectMapper objectMapper = new JsonMapper();

    @Test
    void shouldSerializeCreatedAtAsYearMonthDayWhenConvertingToJson() throws Exception {
        // given
        CustomerResponse response = new CustomerResponse();
        response.setCreatedAt(LocalDateTime.of(2025, 9, 30, 1, 7, 5));

        // when
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(response));

        // then
        assertThat(json.get("created_at").asString()).isEqualTo("2025-09-30 01:07:05");
    }
}
