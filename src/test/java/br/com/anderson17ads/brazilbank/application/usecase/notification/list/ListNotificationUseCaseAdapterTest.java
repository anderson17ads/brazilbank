package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerExistsByUuidPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListNotificationUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private NotificationRepository notificationRepository;

    private ListNotificationUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new ListNotificationUseCaseAdapter(
                new CheckCustomerExistsByUuidPolicy(customerRepository), notificationRepository
        );
    }

    @Test
    void shouldReturnRequestedPageWhenCustomerExists() {
        // given
        PageResult<Notification> page = new PageResult<>(Collections.<Notification>emptyList(), 2, 10, 25);
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(true);
        when(notificationRepository.findByCustomerId(CUSTOMER_ID, 2, 10)).thenReturn(page);

        // when
        PageResult<Notification> result = useCase.execute(new ListNotificationCommand(CUSTOMER_ID, 2, 10));

        // then
        assertThat(result).isSameAs(page);
    }

    @Test
    void shouldThrowNotFoundInsteadOfEmptyPageWhenCustomerDoesNotExist() {
        // given
        when(customerRepository.existsById(CUSTOMER_ID)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(new ListNotificationCommand(CUSTOMER_ID, 0, 20)))
                .isInstanceOf(CustomerNotFoundException.class);
        verifyNoInteractions(notificationRepository);
    }
}
