package br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset;

import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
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

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PasswordResetRepository passwordResetRepository;

    private RequestPasswordResetUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                return operation.get();
            }
        };
        useCase = new RequestPasswordResetUseCaseAdapter(customerRepository, passwordResetRepository, unitOfWork);
    }

    @Test
    void shouldRecordAnEmailDueWithoutAnyCodeWhenTheEmailBelongsToACustomer() {
        // given
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(" Maria.Silva@example.com "));

        // then: the code is made only when the e-mail is sent
        PasswordReset saved = saved();
        assertThat(saved.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getCodeHash()).isNull();
        assertThat(saved.isDueForDeliveryAt(LocalDateTime.now())).isTrue();
    }

    @Test
    void shouldLockTheCustomerBeforeSavingTheRequest() {
        // given
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then: the first request has no row to lock, so two at once would both insert one
        InOrder order = inOrder(customerRepository, passwordResetRepository);
        order.verify(customerRepository).lockById(CUSTOMER_ID);
        order.verify(passwordResetRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(passwordResetRepository).save(any(PasswordReset.class));
    }

    @Test
    void shouldReplaceTheRequestWhenTheLastOneIsOlderThanAMinute() {
        // given
        givenCustomer();
        LocalDateTime before = LocalDateTime.now().minusMinutes(2);
        PasswordReset previous = PasswordReset.request(CUSTOMER_ID, before);
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(previous));

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then
        assertThat(saved().wasRequestedAt(before)).isFalse();
    }

    @Test
    void shouldChangeNothingWhenTheLastCodeWasAskedLessThanAMinuteAgo() {
        // given
        givenCustomer();
        PasswordReset previous = PasswordReset.request(CUSTOMER_ID, LocalDateTime.now().minusSeconds(10));
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(previous));

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then: no flood of e-mails, and the previous code keeps working
        verify(passwordResetRepository, never()).save(any());
    }

    @Test
    void shouldAnswerTheSameAndRecordNothingWhenTheEmailIsNotACustomer() {
        // given
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when
        useCase.execute(new RequestPasswordResetCommand(EMAIL.getValue()));

        // then
        verifyNoInteractions(passwordResetRepository);
    }

    @Test
    void shouldRefuseAnInvalidEmail() {
        assertThatThrownBy(() -> useCase.execute(new RequestPasswordResetCommand("not-an-email")))
                .isInstanceOf(InvalidCustomerException.class);
        verifyNoInteractions(customerRepository, passwordResetRepository);
    }

    private PasswordReset saved() {
        ArgumentCaptor<PasswordReset> saved = ArgumentCaptor.forClass(PasswordReset.class);
        verify(passwordResetRepository).save(saved.capture());
        return saved.getValue();
    }

    private void givenCustomer() {
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.of(customer()));
    }

    static Customer customer() {
        return new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        );
    }
}
