package br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset;

import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.InvalidCustomerException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestPasswordResetUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String CODE = "04817263";
    private static final String CODE_HASH = "code-hash";

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PasswordResetRepository passwordResetRepository;

    @Mock
    private PasswordResetCodes passwordResetCodes;

    @Mock
    private PasswordResetSender passwordResetSender;

    private RequestPasswordResetUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                return operation.get();
            }
        };
        useCase = new RequestPasswordResetUseCaseAdapter(
                customerRepository, passwordResetRepository, passwordResetCodes, passwordResetSender, unitOfWork
        );
    }

    @Test
    void shouldSaveTheHashAndSendTheCodeWhenTheEmailBelongsToACustomer() {
        // given
        givenCode();
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(" Maria.Silva@example.com "));

        // then
        ArgumentCaptor<PasswordReset> saved = ArgumentCaptor.forClass(PasswordReset.class);
        verify(passwordResetRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getValue().getCodeHash()).isEqualTo(CODE_HASH);
        verify(passwordResetSender).send(EMAIL, CODE, PasswordReset.VALIDITY);
    }

    @Test
    void shouldLockTheCustomerBeforeSavingTheCode() {
        // given
        givenCode();
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then: the first request has no row to lock, so two at once would both insert one
        InOrder order = inOrder(customerRepository, passwordResetRepository, passwordResetSender);
        order.verify(customerRepository).lockById(CUSTOMER_ID);
        order.verify(passwordResetRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(passwordResetRepository).save(any(PasswordReset.class));
        order.verify(passwordResetSender).send(EMAIL, CODE, PasswordReset.VALIDITY);
    }

    @Test
    void shouldReplaceTheCodeWhenTheLastOneIsOlderThanAMinute() {
        // given
        givenCode();
        givenCustomer();
        PasswordReset previous = PasswordReset.request(CUSTOMER_ID, "old-hash", LocalDateTime.now().minusMinutes(2));
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(previous));

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then
        ArgumentCaptor<PasswordReset> saved = ArgumentCaptor.forClass(PasswordReset.class);
        verify(passwordResetRepository).save(saved.capture());
        assertThat(saved.getValue().getCodeHash()).isEqualTo(CODE_HASH);
        verify(passwordResetSender).send(EMAIL, CODE, PasswordReset.VALIDITY);
    }

    @Test
    void shouldSendNothingWhenTheLastCodeWasAskedLessThanAMinuteAgo() {
        // given
        givenCode();
        givenCustomer();
        PasswordReset previous = PasswordReset.request(CUSTOMER_ID, "old-hash", LocalDateTime.now().minusSeconds(10));
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(previous));

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then: no flood of e-mails, and the previous code keeps working
        verify(passwordResetRepository, never()).save(any());
        verifyNoInteractions(passwordResetSender);
    }

    @Test
    void shouldAnswerTheSameAndSendNothingWhenTheEmailIsNotACustomer() {
        // given
        givenCode();
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then: the code was made and hashed anyway, so the answer takes as long as for a customer
        verify(passwordResetCodes).hash(CODE);
        verifyNoInteractions(passwordResetRepository, passwordResetSender);
    }

    @Test
    void shouldRefuseAnInvalidEmail() {
        assertThatThrownBy(() -> useCase.execute(new RequestPasswordResetCommand("not-an-email")))
                .isInstanceOf(InvalidCustomerException.class);
        verifyNoInteractions(customerRepository, passwordResetRepository, passwordResetSender);
    }

    private void givenCode() {
        when(passwordResetCodes.generate()).thenReturn(CODE);
        when(passwordResetCodes.hash(CODE)).thenReturn(CODE_HASH);
    }

    private void givenCustomer() {
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        )));
    }
}
