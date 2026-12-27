package br.com.anderson17ads.brazilbank.application.port;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A password reset whose e-mail is due: the code is made only when it is sent.
 *
 * @param requestedAt tells this request from a newer one that may replace it in the meantime
 * @param traceParent Opaque to the application: the adapters record it with the request and use it to continue the
 *                    same trace when sending. May be null.
 */
public record PasswordResetEmail(
        UUID customerId,
        LocalDateTime requestedAt,
        String traceParent
) {
}
