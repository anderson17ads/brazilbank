package br.com.anderson17ads.brazilbank.adapters.outbound.entities;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

@Entity
@Table(name = "login_attempts")
@Setter
@Getter
@NoArgsConstructor
public class JpaLoginAttemptsEntity {
    @Id
    private String emailHash;

    private int failedCount;
    private LocalDateTime firstFailureAt;
    private LocalDateTime lockedUntil;
}
