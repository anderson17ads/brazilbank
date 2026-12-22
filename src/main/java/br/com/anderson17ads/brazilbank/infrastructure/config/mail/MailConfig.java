package br.com.anderson17ads.brazilbank.infrastructure.config.mail;

import br.com.anderson17ads.brazilbank.adapters.outbound.mail.SmtpPasswordResetSenderAdapter;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import io.opentelemetry.api.OpenTelemetry;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * E-mails to customers (today, the password reset code), sent through SMTP.
 */
@Configuration
public class MailConfig {
    static final String MAIL_EXECUTOR = "mailExecutor";
    private static final int THREADS = 2;
    /**
     * Bounded: with the mail server down, messages pile up here. Past the limit they are dropped (the customer asks
     * again) instead of filling the memory.
     */
    private static final int QUEUE_CAPACITY = 500;
    private static final int SECONDS_TO_FINISH_ON_SHUTDOWN = 10;

    /**
     * Not a default candidate: an Executor bean would replace the one Spring Boot creates for the rest of the
     * application. This one is only for e-mails, injected by name.
     */
    @Bean(name = MAIL_EXECUTOR, defaultCandidate = false)
    public ThreadPoolTaskExecutor mailExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("mail-");
        executor.setCorePoolSize(THREADS);
        executor.setMaxPoolSize(THREADS);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        // Messages already accepted are sent before the application stops
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(SECONDS_TO_FINISH_ON_SHUTDOWN);
        return executor;
    }

    @Bean
    public PasswordResetSender passwordResetSender(
            JavaMailSender mailSender,
            @Qualifier(MAIL_EXECUTOR) ThreadPoolTaskExecutor mailExecutor,
            OpenTelemetry openTelemetry,
            @Value("${mail.from}") String from,
            @Value("${spring.mail.password:}") String mailPassword
    ) {
        requirePassword(mailPassword);
        return new SmtpPasswordResetSenderAdapter(mailSender, mailExecutor, openTelemetry, from);
    }

    /**
     * No default value, as with JWT_SECRET: it would be public in the repository. Without it, the application would
     * start and every code would fail to leave, in silence.
     */
    static void requirePassword(String mailPassword) {
        if (mailPassword.isBlank()) {
            throw new IllegalStateException("Set MAIL_PASSWORD (environment or .env file). See README.");
        }
    }
}
