package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Setter
@Getter
@NoArgsConstructor
public class JpaNotificationEntity {
    @Id
    @GeneratedValue
    private UUID id;

    private UUID customerId;
    private UUID transferId;
    @Enumerated(EnumType.STRING)
    private NotificationType type;
    private String message;
    private LocalDateTime createdAt;

    public JpaNotificationEntity(Notification notification) {
        this.id = notification.getId();
        this.customerId = notification.getCustomerId();
        this.transferId = notification.getTransferId();
        this.type = notification.getType();
        this.message = notification.getMessage();
        this.createdAt = notification.getCreatedAt();
    }
}
