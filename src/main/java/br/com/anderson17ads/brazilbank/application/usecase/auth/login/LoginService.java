package br.com.anderson17ads.brazilbank.application.usecase.auth.login;

import br.com.anderson17ads.brazilbank.application.command.auth.LoginCommand;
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
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * A login counts its failures in one of two places:
 * <ul>
 *     <li>on the trusted device it came from, when it sent the token of one of the customer's devices: each device
 *     has its own count, so the lock of the e-mail does not keep the customer out of the devices they use;</li>
 *     <li>on the e-mail ({@link LoginAttempts}), shared by every other login, wherever it comes from.</li>
 * </ul>
 * Whoever knows someone's e-mail can still lock it with wrong passwords, but only for the logins without a trusted
 * device; and whoever guesses from many places still shares one lock.
 */
public class LoginService implements LoginUseCase {
    private final CustomerRepository customerRepository;
    private final CredentialRepository credentialRepository;
    private final LoginAttemptsRepository loginAttemptsRepository;
    private final TrustedDeviceRepository trustedDeviceRepository;
    private final PasswordHasher passwordHasher;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenSecrets tokenSecrets;
    private final Duration sessionDuration;
    private final Duration rememberDeviceFor;
    private final UnitOfWork unitOfWork;
    private final String decoyHash;

    /**
     * @param sessionDuration   how long the client may refresh its access token without logging in again
     * @param rememberDeviceFor how long a device stays trusted after the last login from it
     */
    public LoginService(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            PasswordHasher passwordHasher,
            AccessTokenIssuer accessTokenIssuer,
            RefreshTokenRepository refreshTokenRepository,
            TokenSecrets tokenSecrets,
            Duration sessionDuration,
            Duration rememberDeviceFor,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.loginAttemptsRepository = loginAttemptsRepository;
        this.trustedDeviceRepository = trustedDeviceRepository;
        this.passwordHasher = passwordHasher;
        this.accessTokenIssuer = accessTokenIssuer;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenSecrets = tokenSecrets;
        this.sessionDuration = sessionDuration;
        this.rememberDeviceFor = rememberDeviceFor;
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
        return unitOfWork.execute(() -> attempt(email, command)).tokensOrThrow();
    }

    private LoginOutcome attempt(Email email, LoginCommand command) {
        String password = command.password();
        LocalDateTime now = LocalDateTime.now();
        Optional<UUID> customerId = customerRepository.findByEmail(email).map(Customer::getId);
        Optional<TrustedDevice> trusted = trustedDevice(command.deviceToken(), customerId, now);
        if (trusted.isPresent()) {
            return attemptFromTrustedDevice(trusted.get(), password, command.device(), now);
        }
        return attemptFromAnywhere(email, customerId, password, command.device(), now);
    }

    /**
     * Only a device of this very customer, still remembered. Any other token (unknown, forgotten, of someone else)
     * changes nothing: the login is like one without a token. An e-mail that is not a customer never has a device, so
     * it is answered exactly as before, revealing nothing.
     */
    private Optional<TrustedDevice> trustedDevice(String deviceToken, Optional<UUID> customerId, LocalDateTime now) {
        if (deviceToken == null || deviceToken.isBlank() || customerId.isEmpty()) {
            return Optional.empty();
        }
        return trustedDeviceRepository.lockByTokenHash(tokenSecrets.hash(deviceToken))
                .filter(device -> device.isTrustedFor(customerId.get(), now));
    }

    /**
     * The device is locked first, and the password read only after: a password change in progress forgets the
     * devices before ending the sessions, so it waits for this login, and then ends the session it creates.
     */
    private LoginOutcome attemptFromTrustedDevice(
            TrustedDevice device, String password, String deviceDescription, LocalDateTime now
    ) {
        if (device.isLockedAt(now)) {
            return LoginOutcome.locked(device.remainingLockAt(now));
        }

        Optional<Credential> credential = credentialRepository.findByCustomerId(device.getCustomerId());
        if (!passwordMatches(password, credential)) {
            device.registerFailureAt(now);
            trustedDeviceRepository.save(device);
            return LoginOutcome.invalid();
        }

        device.loggedInAt(now, rememberDeviceFor);
        trustedDeviceRepository.save(device);
        return LoginOutcome.success(startSession(device.getCustomerId(), deviceDescription, now), null);
    }

    /**
     * A locked e-mail is refused before the password is even checked: otherwise the guessing would go on during
     * the lock, and the right password found meanwhile would still get in. The password is read only after the
     * lock: a password change in progress holds it, so this login reads the new one.
     */
    private LoginOutcome attemptFromAnywhere(
            Email email, Optional<UUID> customerId, String password, String deviceDescription, LocalDateTime now
    ) {
        LoginAttempts attempts = loginAttemptsRepository.lockByEmail(email);
        if (attempts.isLockedAt(now)) {
            return LoginOutcome.locked(attempts.remainingLockAt(now));
        }

        Optional<Credential> credential = customerId.flatMap(credentialRepository::findByCustomerId);
        if (!passwordMatches(password, credential)) {
            attempts.registerFailureAt(now);
            loginAttemptsRepository.save(attempts);
            return LoginOutcome.invalid();
        }

        loginAttemptsRepository.deleteByEmail(email);
        UUID loggedIn = credential.get().getCustomerId();
        return LoginOutcome.success(startSession(loggedIn, deviceDescription, now), trustDevice(loggedIn, now));
    }

    /**
     * A new session: the access token, and the first refresh token of the session. The client gets the secret; only
     * its hash is saved.
     */
    private AuthTokens startSession(UUID customerId, String deviceDescription, LocalDateTime now) {
        String secret = tokenSecrets.generate();
        RefreshToken session = RefreshToken.startSession(customerId, tokenSecrets.hash(secret), now, sessionDuration,
                deviceDescription);
        refreshTokenRepository.save(session);
        return new AuthTokens(accessTokenIssuer.issue(customerId, session.getFamilyId()), secret);
    }

    /**
     * The device of this login becomes trusted. Like the refresh token, the client gets the secret, and only its hash
     * is saved.
     *
     * @return the device token
     */
    private String trustDevice(UUID customerId, LocalDateTime now) {
        String secret = tokenSecrets.generate();
        trustedDeviceRepository.save(TrustedDevice.trust(customerId, tokenSecrets.hash(secret), now, rememberDeviceFor));
        return secret;
    }

    /**
     * Without a credential (an unknown e-mail), the password is still compared, against a hash that matches nothing.
     * Without it the answer would come much faster than for a wrong password, and the time alone would reveal who is a
     * customer.
     */
    private boolean passwordMatches(String password, Optional<Credential> credential) {
        String hash = credential.map(Credential::getPasswordHash).orElse(decoyHash);
        boolean matches = passwordHasher.matches(password, hash);
        return credential.isPresent() && matches;
    }

    private static final class LoginOutcome {
        private final AuthTokens tokens;
        private final Duration lockedFor;

        private LoginOutcome(AuthTokens tokens, Duration lockedFor) {
            this.tokens = tokens;
            this.lockedFor = lockedFor;
        }

        /**
         * @param newDeviceToken the token of a device that just became trusted, or null when the login came from one
         *                       (which keeps the token it has)
         */
        static LoginOutcome success(AuthTokens session, String newDeviceToken) {
            return new LoginOutcome(new AuthTokens(session.accessToken(), session.refreshToken(), newDeviceToken), null);
        }

        static LoginOutcome invalid() {
            return new LoginOutcome(null, null);
        }

        static LoginOutcome locked(Duration lockedFor) {
            return new LoginOutcome(null, lockedFor);
        }

        AuthTokens tokensOrThrow() {
            if (lockedFor != null) {
                throw new TooManyLoginAttemptsException(lockedFor);
            }
            if (tokens == null) {
                throw new InvalidCredentialsException();
            }
            return tokens;
        }
    }
}
