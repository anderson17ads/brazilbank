package br.com.anderson17ads.brazilbank.application.usecase.auth.changePassword;

import br.com.anderson17ads.brazilbank.application.command.auth.ChangePasswordCommand;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.SamePasswordException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.WrongCurrentPasswordException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class ChangePasswordUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String CURRENT = "my-password-123";
    private static final String NEW = "my-new-password-456";
    private static final String HASH = "stored-hash";
    private static final String NEW_HASH = "new-hash";

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CredentialRepository credentialRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private TrustedDeviceRepository trustedDeviceRepository;

    @Mock
    private LoginAttemptsRepository loginAttemptsRepository;

    @Mock
    private PasswordHasher passwordHasher;

    private LoginAttempts attempts;
    private Credential credential;
    private boolean ranInsideUnitOfWork;
    private ChangePasswordUseCaseAdapter useCase;

    @BeforeEach
    void setUp() {
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        attempts = LoginAttempts.none(EMAIL);
        credential = new Credential(CUSTOMER_ID, HASH);
        useCase = new ChangePasswordUseCaseAdapter(
                customerRepository, credentialRepository, loginAttemptsRepository, passwordHasher,
                refreshTokenRepository, trustedDeviceRepository, unitOfWork
        );
    }

    @Test
    void shouldSaveTheHashOfTheNewPasswordWhenCurrentOneMatches() {
        // given
        givenCustomerWithCredential();
        when(passwordHasher.matches(CURRENT, HASH)).thenReturn(true);
        when(passwordHasher.matches(NEW, HASH)).thenReturn(false);
        when(passwordHasher.hash(any(Password.class))).thenReturn(NEW_HASH);

        // when
        useCase.execute(command(CURRENT, NEW));

        // then
        assertThat(ranInsideUnitOfWork).isTrue();
        assertThat(credential.getPasswordHash()).isEqualTo(NEW_HASH);
        assertThat(credential.getUpdatedAt()).isNotNull();
        verify(credentialRepository).save(credential);
        verify(loginAttemptsRepository).deleteByEmail(EMAIL);
        // every session ends, so a stolen refresh token stops working; the devices are forgotten first, so a login
        // from one in progress finishes before, and its session is ended too
        InOrder order = inOrder(trustedDeviceRepository, refreshTokenRepository);
        order.verify(trustedDeviceRepository).deleteAllOfCustomer(CUSTOMER_ID);
        order.verify(refreshTokenRepository).revokeAllOfCustomer(eq(CUSTOMER_ID), any(LocalDateTime.class));
    }

    @Test
    void shouldCountAFailedLoginWhenCurrentPasswordIsWrong() {
        // given
        givenCustomerWithCredential();
        when(passwordHasher.matches("wrong", HASH)).thenReturn(false);

        // when / then
        assertThatThrownBy(() -> useCase.execute(command("wrong", NEW)))
                .isInstanceOf(WrongCurrentPasswordException.class)
                .hasMessage("Current password is wrong");
        assertThat(attempts.getFailedCount()).isEqualTo(1);
        verify(loginAttemptsRepository).save(attempts);
        verify(credentialRepository, never()).save(any());
    }

    @Test
    void shouldRefuseWithoutCheckingThePasswordWhenEmailIsLocked() {
        // given
        givenCustomer();
        when(loginAttemptsRepository.lockByEmail(EMAIL)).thenReturn(attempts);
        LocalDateTime start = LocalDateTime.now();
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            attempts.registerFailureAt(start);
        }

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CURRENT, NEW)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
        verify(passwordHasher, never()).matches(anyString(), anyString());
        verifyNoInteractions(credentialRepository);
    }

    @Test
    void shouldRefuseANewPasswordEqualToTheCurrentOne() {
        // given
        givenCustomerWithCredential();
        when(passwordHasher.matches(CURRENT, HASH)).thenReturn(true);

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CURRENT, CURRENT)))
                .isInstanceOf(SamePasswordException.class)
                .hasMessage("New password must be different from the current one");
        assertThat(credential.getPasswordHash()).isEqualTo(HASH);
        verify(credentialRepository, never()).save(any());
    }

    @Test
    void shouldCountAFailureWhenCustomerHasNoPassword() {
        // given
        givenCustomer();
        when(loginAttemptsRepository.lockByEmail(EMAIL)).thenReturn(attempts);
        when(credentialRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CURRENT, NEW)))
                .isInstanceOf(WrongCurrentPasswordException.class);
        verify(loginAttemptsRepository).save(attempts);
    }

    @Test
    void shouldValidateTheNewPasswordBeforeOpeningTheTransaction() {
        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CURRENT, "short")))
                .isInstanceOf(InvalidPasswordException.class);
        assertThat(ranInsideUnitOfWork).isFalse();
        verifyNoInteractions(customerRepository, loginAttemptsRepository, credentialRepository, passwordHasher);
    }

    @Test
    void shouldThrowExceptionWhenCustomerDoesNotExist() {
        // given
        when(customerRepository.findById(CUSTOMER_ID)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> useCase.execute(command(CURRENT, NEW)))
                .isInstanceOf(CustomerNotFoundException.class);
        assertThat(ranInsideUnitOfWork).isFalse();
    }

    private static ChangePasswordCommand command(String current, String newPassword) {
        return new ChangePasswordCommand(CUSTOMER_ID, current, newPassword);
    }

    private void givenCustomerWithCredential() {
        givenCustomer();
        when(loginAttemptsRepository.lockByEmail(EMAIL)).thenReturn(attempts);
        when(credentialRepository.lockByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(credential));
    }

    private void givenCustomer() {
        when(customerRepository.findById(CUSTOMER_ID)).thenReturn(Optional.of(new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        )));
    }
}
