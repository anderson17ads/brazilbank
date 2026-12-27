package br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;

import java.time.Duration;
import java.time.LocalDateTime;

public class GetPasswordResetEmailBacklogUseCaseAdapter implements GetPasswordResetEmailBacklogUseCase {
    private final PasswordResetEmailQueue passwordResetEmailQueue;

    public GetPasswordResetEmailBacklogUseCaseAdapter(PasswordResetEmailQueue passwordResetEmailQueue) {
        this.passwordResetEmailQueue = passwordResetEmailQueue;
    }

    @Override
    public Duration execute() {
        LocalDateTime now = LocalDateTime.now();
        return passwordResetEmailQueue.oldestWaitingSince(now)
                .map(since -> Duration.between(since, now))
                .orElse(Duration.ZERO);
    }
}
