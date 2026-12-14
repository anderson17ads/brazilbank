package br.com.anderson17ads.brazilbank.adapters.inbound.dto.notification;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.JsonDateFormats;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class NotificationResponse {
    private UUID id;
    @JsonProperty("customer_id")
    private UUID customerId;
    private NotificationType type;
    private String message;
    @JsonProperty("transfer_id")
    private UUID transferId;
    @JsonProperty("created_at")
    @JsonFormat(pattern = JsonDateFormats.DATE_TIME)
    private LocalDateTime createdAt;
}
