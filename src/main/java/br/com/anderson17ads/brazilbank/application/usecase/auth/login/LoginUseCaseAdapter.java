package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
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
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class LoginUseCaseAdapter implements LoginUseCase {
    private final CustomerRepository customerRepository;
    private final CredentialRepository credentialRepository;
    private final LoginAttemptsRepository loginAttemptsRepository;
    private final PasswordHasher passwordHasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenSecrets refreshTokenSecrets;
    private final Duration sessionDuration;
    private final UnitOfWork unitOfWork;
    private final String decoyHash;

    /**
     * @param sessionDuration how long the client may refresh its access token without logging in again
     */
    public LoginUseCaseAdapter(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenSecrets refreshTokenSecrets,
            Duration sessionDuration,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.loginAttemptsRepository = loginAttemptsRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenSecrets = refreshTokenSecrets;
        this.sessionDuration = sessionDuration;
        this.unitOfWork = unitOfWork;
        this.decoyHash = passwordHasher.hash(Password.of(UUID.randomUUID().toString()));
    }

    /**
     * The outcome leaves the unit of work as a value and only then becomes an exception: throwing inside it would
     * undo the transaction, and the failed attempt would never be counted.
     */
    @Override
    public AuthTokens execute(LoginCommand command) {
        Email email = Email.of(command.email());
        return unitOfWork.execute(() -> attempt(email, command.password())).tokenOrThrow();
    }

    /**
     * A locked e-mail is refused before the password is even checked: otherwise the guessing would go on during
     * the lock, and the right password found meanwhile would still get in.
     */
    private LoginOutcome attempt(Email email, String password) {
        LocalDateTime now = LocalDateTime.now();
        LoginAttempts attempts = loginAttemptsRepository.lockByEmail(email);
        if (attempts.isLockedAt(now)) {
            return LoginOutcome.locked(attempts.remainingLockAt(now));
        }

        Optional<UUID> customerId = checkPassword(email, password);
        if (customerId.isEmpty()) {
            attempts.registerFailureAt(now);
            loginAttemptsRepository.save(attempts);
            return LoginOutcome.invalid();
        }

        loginAttemptsRepository.deleteByEmail(email);
        return LoginOutcome.success(startSession(customerId.get(), now));
    }

    /**
     * A new session: the access token, and the first refresh token of the session. The client gets the secret; only
     * its hash is saved.
     */
    private AuthTokens startSession(UUID customerId, LocalDateTime now) {
        String secret = refreshTokenSecrets.generate();
        refreshTokenRepository.save(RefreshToken.startSession(
                customerId, refreshTokenSecrets.hash(secret), now, sessionDuration
        ));
        return new AuthTokens(accessTokenIssuer.issue(customerId), secret);
    }

    /**
     * An unknown e-mail is also compared, against a hash that matches nothing. Without it the answer would
     * come much faster than for a wrong password, and the time alone would reveal who is a customer.
     *
     * @return the customer, when the password is right
     */
    private Optional<UUID> checkPassword(Email email, String password) {
        Optional<Credential> credential = findCredential(email);
        String hash = credential.map(Credential::getPasswordHash).orElse(decoyHash);

        boolean passwordMatches = passwordHasher.matches(password, hash);
        if (credential.isEmpty() || !passwordMatches) {
            return Optional.empty();
        }
        return Optional.of(credential.get().getCustomerId());
    }

    private Optional<Credential> findCredential(Email email) {
        return customerRepository.findByEmail(email)
                .flatMap(customer -> credentialRepository.findByCustomerId(customer.getId()));
    }

    private static final class LoginOutcome {
        private final AuthTokens token;
        private final Duration lockedFor;

        private LoginOutcome(AuthTokens token, Duration lockedFor) {
            this.token = token;
            this.lockedFor = lockedFor;
        }

        static LoginOutcome success(AuthTokens token) {
            return new LoginOutcome(token, null);
        }

        static LoginOutcome invalid() {
            return new LoginOutcome(null, null);
        }

        static LoginOutcome locked(Duration lockedFor) {
            return new LoginOutcome(null, lockedFor);
        }

        AuthTokens tokenOrThrow() {
            if (lockedFor != null) {
                throw new TooManyLoginAttemptsException(lockedFor);
            }
            if (token == null) {
                throw new InvalidCredentialsException();
            }
            return token;
        }
    }
}
