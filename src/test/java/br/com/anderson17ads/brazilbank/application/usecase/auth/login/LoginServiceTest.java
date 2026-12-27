package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.TokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDevice;
import br.com.anderson17ads.brazilbank.domain.credential.TrustedDeviceRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidCredentialsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Document;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String PASSWORD = "my-password-123";
    private static final String HASH = "stored-hash";
    private static final String DECOY_HASH = "decoy-hash";
    private static final Duration SESSION_DURATION = Duration.ofDays(7);
    private static final Duration REMEMBER_DEVICE_FOR = Duration.ofDays(90);
    private static final String DEVICE_TOKEN = "device-secret";
    private static final String DEVICE_HASH = "device-hash";

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CredentialRepository credentialRepository;

    @Mock
    private PasswordHasher passwordHasher;

    @Mock
    private AccessTokenIssuer accessTokenIssuer;

    @Mock
    private LoginAttemptsRepository loginAttemptsRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private TokenSecrets tokenSecrets;

    @Mock
    private TrustedDeviceRepository trustedDeviceRepository;

    private LoginAttempts attempts;
    private boolean ranInsideUnitOfWork;
    private LoginService useCase;

    @BeforeEach
    void setUp() {
        when(passwordHasher.hash(any(Password.class))).thenReturn(DECOY_HASH);
        UnitOfWork unitOfWork = new UnitOfWork() {
            @Override
            public <T> T execute(Supplier<T> operation) {
                ranInsideUnitOfWork = true;
                return operation.get();
            }
        };
        attempts = LoginAttempts.none(EMAIL);
        // Lenient: a login from a trusted device never touches the e-mail's attempts
        lenient().when(loginAttemptsRepository.lockByEmail(EMAIL)).thenReturn(attempts);
        useCase = new LoginService(
                customerRepository, credentialRepository, loginAttemptsRepository, trustedDeviceRepository,
                passwordHasher, accessTokenIssuer, refreshTokenRepository, tokenSecrets, SESSION_DURATION,
                REMEMBER_DEVICE_FOR, unitOfWork
        );
    }

    @Test
    void shouldIssueTokenForTheCustomerWhenPasswordMatches() {
        // given
        givenCustomer();
        givenCredential();
        when(passwordHasher.matches(PASSWORD, HASH)).thenReturn(true);
        AccessToken token = new AccessToken("token", Duration.ofMinutes(15));
        when(accessTokenIssuer.issue(eq(CUSTOMER_ID), any())).thenReturn(token);
        when(tokenSecrets.generate()).thenReturn("refresh-secret", DEVICE_TOKEN);
        when(tokenSecrets.hash("refresh-secret")).thenReturn("refresh-hash");
        when(tokenSecrets.hash(DEVICE_TOKEN)).thenReturn(DEVICE_HASH);

        // when
        AuthTokens result = useCase.execute(
                new LoginCommand("Maria.Silva@Example.com", PASSWORD, null, "Mozilla/5.0 (iPhone)"));

        // then the client gets the secret; only its hash is saved, in a new session named by the device
        assertThat(result.accessToken()).isSameAs(token);
        assertThat(result.refreshToken()).isEqualTo("refresh-secret");
        assertThat(ranInsideUnitOfWork).isTrue();
        verify(loginAttemptsRepository).deleteByEmail(EMAIL);
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getValue().getTokenHash()).isEqualTo("refresh-hash");
        assertThat(saved.getValue().getDevice()).isEqualTo("Mozilla/5.0 (iPhone)");
        assertThat(Duration.between(saved.getValue().getCreatedAt(), saved.getValue().getExpiresAt()))
                .isEqualTo(SESSION_DURATION);
        // and the access token belongs to that session: ending it refuses the token
        verify(accessTokenIssuer).issue(CUSTOMER_ID, saved.getValue().getFamilyId());
        // and the device becomes trusted, the same way: the client gets the token, only its hash is saved
        assertThat(result.deviceToken()).isEqualTo(DEVICE_TOKEN);
        ArgumentCaptor<TrustedDevice> device = ArgumentCaptor.forClass(TrustedDevice.class);
        verify(trustedDeviceRepository).save(device.capture());
        assertThat(device.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(device.getValue().getTokenHash()).isEqualTo(DEVICE_HASH);
        assertThat(Duration.between(device.getValue().getCreatedAt(), device.getValue().getExpiresAt()))
                .isEqualTo(REMEMBER_DEVICE_FOR);
    }

    @Test
    void shouldLetATrustedDeviceInWhileTheEmailIsLocked() {
        // given an e-mail locked by someone else's wrong passwords, and a device of the customer
        givenLockedEmail();
        givenCustomer();
        givenCredential();
        TrustedDevice device = givenTrustedDevice(CUSTOMER_ID, LocalDateTime.now().plusDays(30));
        when(passwordHasher.matches(PASSWORD, HASH)).thenReturn(true);
        when(accessTokenIssuer.issue(eq(CUSTOMER_ID), any())).thenReturn(new AccessToken("token", Duration.ofMinutes(15)));
        when(tokenSecrets.generate()).thenReturn("refresh-secret");
        when(tokenSecrets.hash("refresh-secret")).thenReturn("refresh-hash");

        // when
        AuthTokens result = useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD, DEVICE_TOKEN));

        // then: in, without even looking at the e-mail's attempts; the device keeps the token it has
        assertThat(result.refreshToken()).isEqualTo("refresh-secret");
        assertThat(result.deviceToken()).isNull();
        verify(loginAttemptsRepository, never()).lockByEmail(any());
        verify(trustedDeviceRepository).save(device);
        assertThat(device.getExpiresAt()).isAfter(LocalDateTime.now().plus(REMEMBER_DEVICE_FOR).minusMinutes(1));
    }

    @Test
    void shouldCountTheFailureOnTheDeviceAndNotOnTheEmail() {
        // given
        givenCustomer();
        givenCredential();
        TrustedDevice device = givenTrustedDevice(CUSTOMER_ID, LocalDateTime.now().plusDays(30));
        when(passwordHasher.matches("wrong", HASH)).thenReturn(false);

        // when
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), "wrong", DEVICE_TOKEN)))
                .isInstanceOf(InvalidCredentialsException.class);

        // then
        assertThat(device.getFailures().getFailedCount()).isEqualTo(1);
        verify(trustedDeviceRepository).save(device);
        assertThat(attempts.getFailedCount()).isZero();
        verify(loginAttemptsRepository, never()).save(any());
    }

    @Test
    void shouldRefuseALockedDeviceWithoutCheckingThePassword() {
        // given a device that failed 5 times
        givenCustomer();
        TrustedDevice device = givenTrustedDevice(CUSTOMER_ID, LocalDateTime.now().plusDays(30));
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            device.registerFailureAt(LocalDateTime.now());
        }

        // when / then
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD, DEVICE_TOKEN)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
        verify(passwordHasher, never()).matches(anyString(), anyString());
        verifyNoInteractions(accessTokenIssuer);
    }

    @Test
    void shouldCountOnTheEmailWhenTheDeviceIsOfAnotherCustomer() {
        // given a locked e-mail, and the device token of someone else
        givenLockedEmail();
        givenCustomer();
        givenTrustedDevice(UUID.randomUUID(), LocalDateTime.now().plusDays(30));

        // when / then: like a login without a device
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD, DEVICE_TOKEN)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
        verify(passwordHasher, never()).matches(anyString(), anyString());
    }

    @Test
    void shouldCountOnTheEmailWhenTheDeviceWasForgotten() {
        // given a locked e-mail, and a device of the customer no longer remembered
        givenLockedEmail();
        givenCustomer();
        givenTrustedDevice(CUSTOMER_ID, LocalDateTime.now().minusMinutes(1));

        // when / then
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD, DEVICE_TOKEN)))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void shouldNotLookForADeviceWhenTheEmailIsNotACustomer() {
        // given
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when / then: answered exactly like a login without a token
        assertLoginFails(PASSWORD, DEVICE_TOKEN);
        verify(passwordHasher).matches(PASSWORD, DECOY_HASH);
        verify(loginAttemptsRepository).save(attempts);
        verifyNoInteractions(trustedDeviceRepository);
    }

    @Test
    void shouldThrowExceptionWhenPasswordIsWrong() {
        // given
        givenCustomer();
        givenCredential();
        when(passwordHasher.matches("wrong", HASH)).thenReturn(false);

        // when / then
        assertLoginFails("wrong");
    }

    @Test
    void shouldFailTheSameWayAndStillCompareThePasswordWhenEmailIsUnknown() {
        // given
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when / then
        assertLoginFails(PASSWORD);
        verify(passwordHasher).matches(PASSWORD, DECOY_HASH);
    }

    @Test
    void shouldFailWhenCustomerHasNoPassword() {
        // given
        givenCustomer();
        when(credentialRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Optional.empty());
        when(passwordHasher.matches(PASSWORD, DECOY_HASH)).thenReturn(true);

        // when / then: not even a match with the decoy lets anyone in
        assertLoginFails(PASSWORD);
    }

    @Test
    void shouldCountTheFailureWhenPasswordIsWrong() {
        // given
        givenCustomer();
        givenCredential();
        when(passwordHasher.matches("wrong", HASH)).thenReturn(false);

        // when
        assertLoginFails("wrong");

        // then
        assertThat(attempts.getFailedCount()).isEqualTo(1);
        verify(loginAttemptsRepository).save(attempts);
    }

    @Test
    void shouldCountTheFailureEvenWhenEmailIsUnknown() {
        // given
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // when
        assertLoginFails(PASSWORD);

        // then: unknown e-mails are locked the same way, so the lock reveals nothing
        verify(loginAttemptsRepository).save(attempts);
    }

    @Test
    void shouldRefuseALockedEmailWithoutCheckingThePassword() {
        // given
        givenLockedEmail();

        // when / then
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD)))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .hasMessage("Too many failed login attempts. Try again later.")
                .satisfies(e -> assertThat(((TooManyLoginAttemptsException) e).getRetryAfter())
                        .isPositive()
                        .isLessThanOrEqualTo(LoginAttempts.LOCK_DURATION));
        verify(passwordHasher, never()).matches(anyString(), anyString());
        verify(loginAttemptsRepository, never()).save(any());
        verifyNoInteractions(credentialRepository, accessTokenIssuer);
    }

    private void assertLoginFails(String password) {
        assertLoginFails(password, null);
    }

    private void assertLoginFails(String password, String deviceToken) {
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), password, deviceToken)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
        verifyNoInteractions(accessTokenIssuer);
    }

    private void givenLockedEmail() {
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            attempts.registerFailureAt(LocalDateTime.now());
        }
    }

    private TrustedDevice givenTrustedDevice(UUID ownerId, LocalDateTime expiresAt) {
        TrustedDevice device = TrustedDevice.trust(ownerId, DEVICE_HASH, expiresAt.minusDays(90), Duration.ofDays(90));
        when(tokenSecrets.hash(DEVICE_TOKEN)).thenReturn(DEVICE_HASH);
        when(trustedDeviceRepository.lockByTokenHash(DEVICE_HASH)).thenReturn(Optional.of(device));
        return device;
    }

    private void givenCustomer() {
        when(customerRepository.findByEmail(EMAIL)).thenReturn(Optional.of(new Customer(
                CUSTOMER_ID, "Maria Silva", EMAIL, Document.of("52998224725"), "11987654321",
                LocalDate.of(1990, 5, 15), LocalDateTime.now(), null, null
        )));
    }

    private void givenCredential() {
        when(credentialRepository.findByCustomerId(CUSTOMER_ID)).thenReturn(Optional.of(new Credential(CUSTOMER_ID, HASH)));
    }
}
