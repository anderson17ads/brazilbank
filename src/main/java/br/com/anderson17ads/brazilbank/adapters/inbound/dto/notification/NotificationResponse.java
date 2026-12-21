package br.com.anderson17ads.brazilbank.adapters.inbound.dto.notification;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificationResponse(
        UUID id,

        @JsonProperty("customer_id")
        UUID customerId,
        NotificationType type,
        String message,

        @JsonProperty("transfer_id")
        UUID transferId,

        @JsonProperty("created_at")
        @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
        LocalDateTime createdAt
) {
}
