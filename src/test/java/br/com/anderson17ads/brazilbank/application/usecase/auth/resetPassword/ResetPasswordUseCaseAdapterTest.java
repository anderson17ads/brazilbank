package br.com.anderson17ads.brazilbank.application.usecase.auth.resetPassword;

import br.com.anderson17ads.brazilbank.application.command.auth.ResetPasswordCommand;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordResetCodeException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResetPasswordUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String CODE = "04817263";
    private static final String CODE_HASH = "code-hash";
    private static final String DECOY_HASH = "decoy-hash";
    private static final String NEW = "my-new-password-456";
    private static final String NEW_HASH = "new-hash";

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PasswordResetRepository passwordResetRepository;

    @Mock
    private CredentialRepository credentialRepository;

    @Mock
    private LoginAttemptsRepository loginAttemptsRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private TrustedDeviceRepository trustedDeviceRepository;

    @Mock
    private PasswordResetCodes passwordResetCodes;

    @Mock
    private PasswordHasher passwordHasher;

    private boolean ranInsideUnitOfWork;
    private PasswordReset passwordReset;
    private ResetPasswordUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        when(passwordResetCodes.generate()).thenReturn("decoy");
        when(passwordResetCodes.hash("decoy")).thenReturn(DECOY_HASH);
        passwordReset = sentAt(LocalDateTime.now().minusMinutes(1));
        useCase = new ResetPasswordUseCaseAdapter(
                customerRepository, passwordResetRepository, credentialRepository, loginAttemptsRepository,
                refreshTokenRepository, trustedDeviceRepository, passwordResetCodes, passwordHasher, unitOfWork
        );
    }

    @Test
    void shouldSetTheNewPasswordAndEndEverySessionWhenTheCodeMatches() {
        // given
        Credential credential = new Credential(CUSTOMER_ID, "old-hash");
        givenCustomerWithReset();
        when(passwordResetCodes.matches(CODE, CODE_HASH)).thenReturn(true);
        when(credentialRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(credential));

        // when
        useCase.execute(command(CODE));

        // then
        assertThat(ranInsideUnitOfWork).isTrue();
        assertThat(credential.getPasswordHash()).isEqualTo(NEW_HASH);
        verify(credentialRepository).save(credential);
        assertThat(passwordReset.getUsedAt()).isNotNull();
        verify(passwordResetRepository).save(passwordReset);
        // someone guessing passwords must not keep the customer out after the reset
        verify(loginAttemptsRepository).deleteByEmail(EMAIL);
        verify(refreshTokenRepository).revokeAllOfCustomer(eq(CUSTOMER_ID), any(LocalDateTime.class));
    }

    @Test
    void shouldCreateTheCredentialWhenTheCustomerNeverHadAPassword() {
        // given
        givenCustomerWithReset();
        when(passwordResetCodes.matches(CODE, CODE_HASH)).thenReturn(true);
        when(credentialRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(command(CODE));

        // then
        ArgumentCaptor<Credential> saved = ArgumentCaptor.forClass(Credential.class);
        verify(credentialRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getValue().getPasswordHash()).isEqualTo(NEW_HASH);
    }

    @Test
    void shouldLockTheResetBeforeTheCredentialAndHashOutsideTheUnitOfWork() {
        // given
        givenCustomerWithReset();
        when(passwordResetCodes.matches(CODE, CODE_HASH)).thenReturn(true);
        when(credentialRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when
        useCase.execute(command(CODE));

        // then: the slow hash comes first, so no lock is held during it
        InOrder order = inOrder(passwordHasher, passwordResetRepository, credentialRepository, trustedDeviceRepository,
                refreshTokenRepository);
        order.verify(passwordHasher).hash(any(Password.class));
        order.verify(passwordResetRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(credentialRepository).lockByCustomerId(CUSTOMER_ID);
        order.verify(trustedDeviceRepository).deleteAllOfCustomer(CUSTOMER_ID);
        order.verify(refreshTokenRepository).revokeAllOfCustomer(eq(CUSTOMER_ID), any(LocalDateTime.class));
    }

    @Test
    void shouldCountTheFailureAndChangeNothingWhenTheCodeIsWrong() {
        // given
        givenCustomerWithReset();
        when(passwordResetCodes.matches("99999999", CODE_HASH)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(command("99999999")))
                .isInstanceOf(InvalidPasswordResetCodeException.class)
                .hasMessage("Invalid or expired code. Ask for a new one.");
        assertThat(passwordReset.getFailedAttempts()).isEqualTo(1);
        verify(passwordResetRepository).save(passwordReset);
        verifyNoInteractions(credentialRepository, loginAttemptsRepository, refreshTokenRepository);
    }

    @Test
    void shouldRefuseEvenTheRightCodeWhenItWasTriedTooManyTimes() {
        // given
        for (int i = 0; i < PasswordReset.MAX_FAILED_ATTEMPTS; i++) {
            passwordReset.registerFailure();
        }
        givenCustomerWithReset();

        // when / then: compared anyway, against a decoy, so the answer takes as long
        assertThatThrownBy(() -> useCase.execute(command(CODE)))
                .isInstanceOf(InvalidPasswordResetCodeException.class);
        verify(passwordResetCodes).matches(CODE, DECOY_HASH);
        verify(passwordResetRepository, never()).save(any());
        verifyNoInteractions(credentialRepository, refreshTokenRepository);
    }

    @Test
    void shouldRefuseTheCodeWhenItExpired() {
        // given
        passwordReset = sentAt(LocalDateTime.now().minusMinutes(16));
        givenCustomerWithReset();

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CODE)))
                .isInstanceOf(InvalidPasswordResetCodeException.class);
        verifyNoInteractions(credentialRepository, refreshTokenRepository);
    }

    @Test
    void shouldRefuseWhenNoCodeWasAsked() {
        // given
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CODE)))
                .isInstanceOf(InvalidPasswordResetCodeException.class);
        verify(passwordResetCodes).matches(CODE, DECOY_HASH);
        verifyNoInteractions(credentialRepository, refreshTokenRepository);
    }

    @Test
    void shouldAnswerTheSameWhenTheEmailIsNotACustomer() {
        // given
        when(passwordHasher.hash(any(Password.class))).thenReturn(NEW_HASH);
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CODE)))
                .isInstanceOf(InvalidPasswordResetCodeException.class)
                .hasMessage("Invalid or expired code. Ask for a new one.");
        verify(passwordResetCodes).matches(CODE, DECOY_HASH);
        assertThat(ranInsideUnitOfWork).isFalse();
    }

    @Test
    void shouldRefuseAnInvalidNewPasswordBeforeLookingAnythingUp() {
        assertThatThrownBy(() -> useCase.execute(new ResetPasswordCommand(EMAIL.getValue(), CODE, "short")))
                .isInstanceOf(InvalidPasswordException.class);
        verifyNoInteractions(customerRepository, passwordResetRepository, passwordHasher);
        verify(passwordResetCodes, never()).matches(anyString(), anyString());
    }

    private void givenCustomerWithReset() {
        givenCustomer();
        when(passwordResetRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(passwordReset));
    }

    private void givenCustomer() {
        when(passwordHasher.hash(any(Password.class))).thenReturn(NEW_HASH);
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        )));
    }

    private static ResetPasswordCommand command(String code) {
        return new ResetPasswordCommand(EMAIL.getValue(), code, NEW);
    }

    @Test
    void shouldRefuseAnyCodeWhenTheEmailWasNotSentYet() {
        // given a request whose code was not made yet
        passwordReset = PasswordReset.request(CUSTOMER_ID, LocalDateTime.now().minusSeconds(5));
        givenCustomerWithReset();

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CODE)))
                .isInstanceOf(InvalidPasswordResetCodeException.class);
    }

    /**
     * A request whose e-mail, with the code of CODE_HASH, was sent at that moment.
     */
    private static PasswordReset sentAt(LocalDateTime at) {
        PasswordReset reset = PasswordReset.request(CUSTOMER_ID, at);
        reset.startDeliveryAt(CODE_HASH, at);
        reset.markDeliveredAt(at);
        return reset;
    }
}
