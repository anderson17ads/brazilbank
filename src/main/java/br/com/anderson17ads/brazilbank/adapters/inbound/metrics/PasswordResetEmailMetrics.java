package br.com.anderson17ads.brazilbank.adapters.inbound.metrics;

import br.com.anderson17ads.brazilbank.application.usecase.auth.passwordResetBacklog.GetPasswordResetEmailBacklogUseCase;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

/**
 * How long the oldest password reset e-mail has been waiting: it grows when the mail server is down (or refuses the
 * API), while every customer who forgot the password waits for a code. Read only when Prometheus collects it.
 */
@Component
public class PasswordResetEmailMetrics implements MeterBinder {
    static final String OLDEST_WAITING_AGE = "brazilbank.password.reset.emails.oldest.waiting.age";
    private static final double MILLIS_PER_SECOND = 1000.0;

    private final GetPasswordResetEmailBacklogUseCase getPasswordResetEmailBacklogUseCase;

    public PasswordResetEmailMetrics(GetPasswordResetEmailBacklogUseCase getPasswordResetEmailBacklogUseCase) {
        this.getPasswordResetEmailBacklogUseCase = getPasswordResetEmailBacklogUseCase;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder(OLDEST_WAITING_AGE, getPasswordResetEmailBacklogUseCase,
                        useCase -> useCase.execute().toMillis() / MILLIS_PER_SECOND)
                .description("How long the oldest password reset e-mail not sent yet has been waiting")
                .baseUnit("seconds")
                .register(registry);
    }
}
