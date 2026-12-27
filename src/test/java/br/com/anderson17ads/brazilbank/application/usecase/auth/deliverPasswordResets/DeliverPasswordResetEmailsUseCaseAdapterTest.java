package br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmail;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliverPasswordResetEmailsUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String CODE = "04817263";
    private static final String CODE_HASH = "code-hash";
    private static final String TRACE_PARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    @Mock
    private PasswordResetEmailQueue passwordResetEmailQueue;

    @Mock
    private PasswordResetRepository passwordResetRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PasswordResetCodes passwordResetCodes;

    @Mock
    private PasswordResetSender passwordResetSender;

    private final List<String> unitsOfWork = new ArrayList<>();
    private DeliverPasswordResetEmailsUseCaseAdapter useCase;
    private PasswordReset request;
    private PasswordResetEmail due;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                unitsOfWork.add("unit of work");
                return operation.get();
            }
        };
        useCase = new DeliverPasswordResetEmailsUseCaseAdapter(
                passwordResetEmailQueue, passwordResetRepository, customerRepository, passwordResetCodes,
                passwordResetSender, unitOfWork
        );
        LocalDateTime requestedAt = LocalDateTime.now().minusSeconds(3);
        request = PasswordReset.request(CUSTOMER_ID, requestedAt);
        due = new PasswordResetEmail(CUSTOMER_ID, requestedAt, TRACE_PARENT);
    }

    @Test
    void shouldMakeTheCodeSaveItsHashAndSendItWhenTheEmailIsDue() {
        // given
        givenDue();
        when(passwordResetSender.send(EMAIL, CODE, PasswordReset.VALIDITY, TRACE_PARENT)).thenReturn(true);

        // when
        int found = useCase.execute();

        // then: the hash is saved before the e-mail leaves, so a code that arrives always works
        assertThat(found).isEqualTo(1);
        InOrder order = inOrder(passwordResetRepository, passwordResetSender);
        order.verify(passwordResetRepository).save(request);
        order.verify(passwordResetSender).send(EMAIL, CODE, PasswordReset.VALIDITY, TRACE_PARENT);
        assertThat(request.getCodeHash()).isEqualTo(CODE_HASH);
        assertThat(request.getDeliveredAt()).isNotNull();
        assertThat(unitsOfWork).hasSize(2);
    }

    @Test
    void shouldLeaveTheEmailToBeTriedAgainWhenTheMailServerRefusesIt() {
        // given
        givenDue();
        when(passwordResetSender.send(EMAIL, CODE, PasswordReset.VALIDITY, TRACE_PARENT)).thenReturn(false);

        // when
        useCase.execute();

        // then
        assertThat(request.getDeliveredAt()).isNull();
        assertThat(request.getDeliveryAttempts()).isEqualTo(1);
        assertThat(request.isDueForDeliveryAt(LocalDateTime.now().plus(PasswordReset.DELIVERY_RETRY_INTERVAL)))
                .isTrue();
    }

    @Test
    void shouldHashTheCodeOutOfTheUnitOfWork() {
        // given
        givenDue();
        when(passwordResetCodes.hash(CODE)).thenAnswer(invocation -> {
            assertThat(unitsOfWork).as("hashing (slow) inside a unit of work would hold the lock").isEmpty();
            return CODE_HASH;
        });

        // when
        useCase.execute();

        // then
        verify(passwordResetCodes).hash(CODE);
    }

    @Test
    void shouldNotSendWhenAnotherInstanceAlreadyStartedTheSameEmail() {
        // given: the other instance took it between the reading and the lock
        givenCode();
        when(passwordResetEmailQueue.findDue(any(), anyInt())).thenReturn(List.of(due));
        request.startDeliveryAt("other-hash", LocalDateTime.now());
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(request));

        // when
        useCase.execute();

        // then
        verify(passwordResetSender, never()).send(any(), anyString(), any(), any());
        assertThat(request.getCodeHash()).isEqualTo("other-hash");
    }

    @Test
    void shouldNotSendTheEmailOfARequestThatWasReplaced() {
        // given: the customer asked again, and the new request has its own e-mail
        givenCode();
        when(passwordResetEmailQueue.findDue(any(), anyInt())).thenReturn(List.of(due));
        PasswordReset newer = PasswordReset.request(CUSTOMER_ID, LocalDateTime.now());
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(newer));

        // when
        useCase.execute();

        // then
        verify(passwordResetSender, never()).send(any(), anyString(), any(), any());
        verify(passwordResetRepository, never()).save(any());
    }

    @Test
    void shouldDoNothingWhenNoEmailIsDue() {
        // given
        when(passwordResetEmailQueue.findDue(any(), eq(DeliverPasswordResetEmailsUseCaseAdapter.BATCH_SIZE)))
                .thenReturn(List.of());

        // when / then
        assertThat(useCase.execute()).isZero();
        verify(passwordResetSender, never()).send(any(), anyString(), any(), any());
    }

    private void givenDue() {
        givenCode();
        when(passwordResetEmailQueue.findDue(any(), anyInt())).thenReturn(List.of(due));
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(request));
        when(customerRepository.findById(CUSTOMER_ID)).thenReturn(Optional.of(new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        )));
    }

    private void givenCode() {
        when(passwordResetCodes.generate()).thenReturn(CODE);
        lenient().when(passwordResetCodes.hash(CODE)).thenReturn(CODE_HASH);
    }
}
