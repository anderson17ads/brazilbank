package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
@Setter
@Getter
@NoArgsConstructor
public class JpaOutboxEventEntity {
    @Id
    @GeneratedValue
    private UUID id;

    private String type;
    private String payload;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
    private String traceParent;

    public JpaOutboxEventEntity(String type, String payload, LocalDateTime createdAt, String traceParent) {
        this.type = type;
        this.payload = payload;
        this.createdAt = createdAt;
        this.traceParent = traceParent;
    }
}
