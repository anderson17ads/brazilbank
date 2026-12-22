package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessToken;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.PasswordHasher;
import br.com.anderson17ads.brazilbank.application.port.RefreshTokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.domain.credential.Credential;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttempts;
import br.com.anderson17ads.brazilbank.domain.credential.LoginAttemptsRepository;
import br.com.anderson17ads.brazilbank.domain.credential.Password;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final Email EMAIL = Email.of("maria.silva@example.com");
    private static final String PASSWORD = "my-password-123";
    private static final String HASH = "stored-hash";
    private static final String DECOY_HASH = "decoy-hash";
    private static final Duration SESSION_DURATION = Duration.ofDays(7);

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
    private RefreshTokenSecrets refreshTokenSecrets;

    private LoginAttempts attempts;
    private boolean ranInsideUnitOfWork;
    private LoginUseCaseAdapter useCase;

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
        when(loginAttemptsRepository.lockByEmail(EMAIL)).thenReturn(attempts);
        useCase = new LoginUseCaseAdapter(
                customerRepository, credentialRepository, loginAttemptsRepository, passwordHasher, accessTokenIssuer,
                refreshTokenRepository, refreshTokenSecrets, SESSION_DURATION, unitOfWork
        );
    }

    @Test
    void shouldIssueTokenForTheCustomerWhenPasswordMatches() {
        // given
        givenCustomer();
        givenCredential();
        when(passwordHasher.matches(PASSWORD, HASH)).thenReturn(true);
        AccessToken token = new AccessToken("token", Duration.ofMinutes(15));
        when(accessTokenIssuer.issue(CUSTOMER_ID)).thenReturn(token);
        when(refreshTokenSecrets.generate()).thenReturn("refresh-secret");
        when(refreshTokenSecrets.hash("refresh-secret")).thenReturn("refresh-hash");

        // when
        AuthTokens result = useCase.execute(new LoginCommand("Maria.Silva@Example.com", PASSWORD));

        // then the client gets the secret; only its hash is saved, in a new session
        assertThat(result.accessToken()).isSameAs(token);
        assertThat(result.refreshToken()).isEqualTo("refresh-secret");
        assertThat(ranInsideUnitOfWork).isTrue();
        verify(loginAttemptsRepository).deleteByEmail(EMAIL);
        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(saved.getValue().getTokenHash()).isEqualTo("refresh-hash");
        assertThat(Duration.between(saved.getValue().getCreatedAt(), saved.getValue().getExpiresAt()))
                .isEqualTo(SESSION_DURATION);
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
        LocalDateTime start = LocalDateTime.now();
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            attempts.registerFailureAt(start);
        }

        // when / then
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), PASSWORD)))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .hasMessage("Too many failed login attempts. Try again later.")
                .satisfies(e -> assertThat(((TooManyLoginAttemptsException) e).getRetryAfter())
                        .isPositive()
                        .isLessThanOrEqualTo(LoginAttempts.LOCK_DURATION));
        verify(passwordHasher, never()).matches(anyString(), anyString());
        verify(loginAttemptsRepository, never()).save(any());
        verifyNoInteractions(customerRepository, accessTokenIssuer);
    }

    private void assertLoginFails(String password) {
        assertThatThrownBy(() -> useCase.execute(new LoginCommand(EMAIL.getValue(), password)))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
        verifyNoInteractions(accessTokenIssuer);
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
