package br.com.anderson17ads.brazilbank.application.usecase.notification.list;

import br.com.anderson17ads.brazilbank.application.command.notification.ListNotificationCommand;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.customer.policy.CheckCustomerAccessPolicy;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListNotificationUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final CursorPage<Notification> PAGE = new CursorPage<>(Collections.<Notification>emptyList(), false);
    private static final PageCursor CURSOR = PageCursor.of(LocalDateTime.of(2025, 9, 30, 1, 0), UUID.randomUUID());

    @Mock
    private NotificationRepository notificationRepository;

    private ListNotificationUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        useCase = new ListNotificationUseCaseAdapter(new CheckCustomerAccessPolicy(), notificationRepository);
    }

    @Test
    void shouldReturnTheNewestNotificationsWhenThereIsNoCursor() {
        // given
        when(notificationRepository.findByCustomerId(CUSTOMER_ID, 10)).thenReturn(PAGE);

        // when
        CursorPage<Notification> result = useCase.execute(new ListNotificationCommand(CUSTOMER_ID, CUSTOMER_ID, null, 10));

        // then
        assertThat(result).isSameAs(PAGE);
    }

    @Test
    void shouldReturnTheNotificationsOlderThanTheCursorWhenOneIsGiven() {
        // given
        when(notificationRepository.findByCustomerIdAfter(CUSTOMER_ID, CURSOR, 10)).thenReturn(PAGE);

        // when
        CursorPage<Notification> result = useCase.execute(new ListNotificationCommand(CUSTOMER_ID, CUSTOMER_ID, CURSOR, 10));

        // then
        assertThat(result).isSameAs(PAGE);
    }

    @Test
    void shouldThrowNotFoundInsteadOfEmptyPageWhenCustomerIsSomeoneElse() {
        // when / then: even with a cursor
        assertThatThrownBy(() -> useCase.execute(new ListNotificationCommand(UUID.randomUUID(), CUSTOMER_ID, CURSOR, 20)))
                .isInstanceOf(CustomerNotFoundException.class);
        verifyNoInteractions(notificationRepository);
    }
}
