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
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidPasswordResetCodeException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Whoever reads the customer's e-mail proves to be the customer, as when the password is changed. So the reset also
 * ends every session (a thief with a refresh token or an access token loses it) and the lock of the login attempts (someone guessing
 * passwords should not keep the customer out after the reset).
 */
public class ResetPasswordUseCaseAdapter implements ResetPasswordUseCase {
    private final CustomerRepository customerRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final CredentialRepository credentialRepository;
    private final LoginAttemptsRepository loginAttemptsRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TrustedDeviceRepository trustedDeviceRepository;
    private final PasswordResetCodes passwordResetCodes;
    private final PasswordHasher passwordHasher;
    private final UnitOfWork unitOfWork;
    private final String decoyHash;

    public ResetPasswordUseCaseAdapter(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            RefreshTokenRepository refreshTokenRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordHasher passwordHasher,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.credentialRepository = credentialRepository;
        this.loginAttemptsRepository = loginAttemptsRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.trustedDeviceRepository = trustedDeviceRepository;
        this.passwordResetCodes = passwordResetCodes;
        this.passwordHasher = passwordHasher;
        this.unitOfWork = unitOfWork;
        this.decoyHash = passwordResetCodes.hash(passwordResetCodes.generate());
    }

    /**
     * The new password is hashed before the unit of work: it is slow on purpose, and would hold the locks meanwhile.
     * As in the login, a refusal leaves the unit of work as a value and only then becomes an exception: the wrong try
     * must stay counted.
     */
    @Override
    public void execute(ResetPasswordCommand command) {
        Password newPassword = Password.of(command.newPassword());
        Email email = Email.of(command.email());
        String newPasswordHash = passwordHasher.hash(newPassword);

        Optional<Customer> customer = customerRepository.findByEmail(email);
        if (customer.isEmpty()) {
            // Compared anyway, so an unknown e-mail takes as long as a wrong code
            passwordResetCodes.matches(command.code(), decoyHash);
            throw new InvalidPasswordResetCodeException();
        }

        boolean reset = unitOfWork.execute(() -> reset(customer.get().getId(), email, command.code(), newPasswordHash));
        if (!reset) {
            throw new InvalidPasswordResetCodeException();
        }
    }

    /**
     * Locks in the same order as the other operations on the credential: the request, then the login attempts, the
     * credential, the trusted devices and the refresh tokens.
     */
    private boolean reset(UUID customerId, Email email, String code, String newPasswordHash) {
        LocalDateTime now = LocalDateTime.now();
        Optional<PasswordReset> passwordReset = passwordResetRepository.lockByCustomerId(customerId)
                .filter(request -> request.isUsableAt(now));
        String codeHash = passwordReset.map(PasswordReset::getCodeHash).orElse(decoyHash);
        boolean codeMatches = passwordResetCodes.matches(code, codeHash);
        if (passwordReset.isEmpty()) {
            return false;
        }
        if (!codeMatches) {
            passwordReset.get().registerFailure();
            passwordResetRepository.save(passwordReset.get());
            return false;
        }

        passwordReset.get().markUsedAt(now);
        passwordResetRepository.save(passwordReset.get());
        loginAttemptsRepository.deleteByEmail(email);
        setPassword(customerId, newPasswordHash);
        // Before the sessions: a login from a device in progress holds the device, so this waits for it, and the
        // session that login creates is ended right below. A device token is not access, but it would let whoever
        // had the old password go on guessing outside the lock of the e-mail.
        trustedDeviceRepository.deleteAllOfCustomer(customerId);
        refreshTokenRepository.revokeAllOfCustomer(customerId, now);
        return true;
    }

    /**
     * A customer registered before passwords existed has no credential: the reset creates it.
     */
    private void setPassword(UUID customerId, String newPasswordHash) {
        Optional<Credential> credential = credentialRepository.lockByCustomerId(customerId);
        if (credential.isPresent()) {
            credential.get().changePassword(newPasswordHash);
            credentialRepository.save(credential.get());
        } else {
            credentialRepository.save(new Credential(customerId, newPasswordHash));
        }
    }
}
