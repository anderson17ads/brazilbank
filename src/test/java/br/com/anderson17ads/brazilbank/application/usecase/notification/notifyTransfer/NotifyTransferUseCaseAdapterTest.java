package br.com.anderson17ads.brazilbank.application.usecase.notification.notifyTransfer;

import br.com.anderson17ads.brazilbank.application.command.notification.NotifyTransferCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountNumber;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import br.com.anderson17ads.brazilbank.domain.account.exception.AccountNotFoundException;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationFactory;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationRepository;
import br.com.anderson17ads.brazilbank.domain.notification.NotificationType;
import br.com.anderson17ads.brazilbank.domain.shared.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotifyTransferUseCaseAdapterTest {

    private static final UUID TRANSFER_ID = UUID.randomUUID();
    private static final UUID SOURCE_ID = UUID.randomUUID();
    private static final UUID TARGET_ID = UUID.randomUUID();
    private static final UUID SENDER_ID = UUID.randomUUID();
    private static final UUID RECEIVER_ID = UUID.randomUUID();
    private static final NotifyTransferCommand COMMAND =
            new NotifyTransferCommand(TRANSFER_ID, SOURCE_ID, TARGET_ID, new BigDecimal("25.00"));

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private NotificationRepository notificationRepository;

    private NotifyTransferUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                return operation.get();
            }
        };
        useCase = new NotifyTransferUseCaseAdapter(
                accountRepository, notificationRepository, new NotificationFactory(), unitOfWork
        );
    }

    @Test
    void shouldNotifySenderAndReceiver() {
        // given
        givenAccount(SOURCE_ID, SENDER_ID, "0000000001-8");
        givenAccount(TARGET_ID, RECEIVER_ID, "0000000002-6");

        // when
        useCase.execute(COMMAND);

        // then
        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(saved.capture());
        List<Notification> notifications = saved.getAllValues();
        assertThat(notifications).extracting(Notification::getTransferId).containsOnly(TRANSFER_ID);
        assertThat(notifications).extracting(Notification::getCreatedAt).doesNotContainNull();

        assertThat(notifications.get(0).getType()).isEqualTo(NotificationType.TRANSFER_SENT);
        assertThat(notifications.get(0).getCustomerId()).isEqualTo(SENDER_ID);
        assertThat(notifications.get(0).getMessage()).isEqualTo("You sent R$ 25.00 to account 0000000002-6");

        assertThat(notifications.get(1).getType()).isEqualTo(NotificationType.TRANSFER_RECEIVED);
        assertThat(notifications.get(1).getCustomerId()).isEqualTo(RECEIVER_ID);
        assertThat(notifications.get(1).getMessage()).isEqualTo("You received R$ 25.00 from account 0000000001-8");
    }

    @Test
    void shouldDoNothingWhenTransferWasAlreadyNotified() {
        // given
        when(notificationRepository.existsByTransferId(TRANSFER_ID)).thenReturn(true);

        // when
        useCase.execute(COMMAND);

        // then
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(accountRepository);
    }

    @Test
    void shouldThrowExceptionWhenAccountDoesNotExist() {
        // given
        when(accountRepository.findById(SOURCE_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(COMMAND)).isInstanceOf(AccountNotFoundException.class);
        verify(notificationRepository, never()).save(any());
    }

    private void givenAccount(UUID id, UUID customerId, String number) {
        when(accountRepository.findById(id)).thenReturn(Optional.of(new Account(
                id, AccountNumber.restore(number), Money.of("100.00"), customerId,
                AccountType.CHECKING, LocalDateTime.now(), null, null, 0L
        )));
    }
}
