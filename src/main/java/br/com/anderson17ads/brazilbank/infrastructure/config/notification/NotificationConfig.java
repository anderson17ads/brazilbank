package br.com.anderson17ads.brazilbank.infrastructure.config.notification;

import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification.JpaNotificationRepository;
import br.com.anderson17ads.brazilbank.adapters.outbound.repositories.notification.JpaNotificationRepositoryAdapter;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.notification.list.ListNotificationUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.notification.list.ListNotificationUseCaseAdapter;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer.NotifyTransferUseCaseAdapter;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationFactory;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationConfig {
    @Bean
    public NotificationRepository notificationRepository(JpaNotificationRepository jpaNotificationRepository) {
        return new JpaNotificationRepositoryAdapter(jpaNotificationRepository);
    }

    @Bean
    public NotificationFactory notificationFactory() {
        return new NotificationFactory();
    }

    @Bean
    public NotifyTransferUseCase notifyTransferUseCase(
            AccountRepository accountRepository,
            NotificationRepository notificationRepository,
            NotificationFactory notificationFactory,
            UnitOfWork unitOfWork
    ) {
        return new NotifyTransferUseCaseAdapter(
                accountRepository, notificationRepository, notificationFactory, unitOfWork
        );
    }

    @Bean
    public ListNotificationUseCase listNotificationUseCase(
            CheckCustomerExistsByUuidPolicy checkCustomerExistsByUuidPolicy,
            NotificationRepository notificationRepository
    ) {
        return new ListNotificationUseCaseAdapter(checkCustomerExistsByUuidPolicy, notificationRepository);
    }
}
