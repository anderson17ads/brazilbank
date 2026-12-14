package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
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
