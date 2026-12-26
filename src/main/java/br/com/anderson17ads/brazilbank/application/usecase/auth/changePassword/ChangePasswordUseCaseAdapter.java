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
import br.com.anderson17ads.brazilbank.domain.credential.exception.SamePasswordException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.TooManyLoginAttemptsException;
import br.com.anderson17ads.brazilbank.domain.credential.exception.WrongCurrentPasswordException;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;
import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import br.com.anderson17ads.brazilbank.domain.exception.DomainException;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * A wrong current password counts as a failed login of the customer's e-mail. Otherwise whoever got hold of a token
 * could guess the password here without limit, and then keep the account after the token expires.
 * <p>
 * A new password ends every session of the customer (all refresh tokens), this one included: whoever stole a token
 * loses it, and every device logs in again with the new password. The access tokens already issued are refused from
 * then on, though they have not expired.
 */
public class ChangePasswordUseCaseAdapter implements ChangePasswordUseCase {
    private final CustomerRepository customerRepository;
    private final CredentialRepository credentialRepository;
    private final LoginAttemptsRepository loginAttemptsRepository;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TrustedDeviceRepository trustedDeviceRepository;
    private final UnitOfWork unitOfWork;

    public ChangePasswordUseCaseAdapter(
            CustomerRepository customerRepository,
            CredentialRepository credentialRepository,
            LoginAttemptsRepository loginAttemptsRepository,
            PasswordHasher passwordHasher,
            RefreshTokenRepository refreshTokenRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.credentialRepository = credentialRepository;
        this.loginAttemptsRepository = loginAttemptsRepository;
        this.passwordHasher = passwordHasher;
        this.refreshTokenRepository = refreshTokenRepository;
        this.trustedDeviceRepository = trustedDeviceRepository;
        this.unitOfWork = unitOfWork;
    }

    /**
     * As in the login, the refusal leaves the unit of work as a value and only then becomes an exception: thrown
     * inside it, the exception would undo the failure that was just counted.
     */
    @Override
    public void execute(ChangePasswordCommand command) {
        Password newPassword = Password.of(command.newPassword());
        Customer customer = customerRepository.findById(command.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(command.customerId()));

        Optional<DomainException> refusal = unitOfWork.execute(
                () -> change(customer, command.currentPassword(), newPassword)
        );
        if (refusal.isPresent()) {
            throw refusal.get();
        }
    }

    /**
     * The lock on the e-mail's attempts also makes two changes of the same password take turns: the second one
     * reads the credential only after the first has saved, and finds its current password no longer valid.
     * The credential is locked too: a refresh in progress finishes first, so the token it creates is revoked below.
     *
     * @return why the change was refused, if it was
     */
    private Optional<DomainException> change(Customer customer, String currentPassword, Password newPassword) {
        LocalDateTime now = LocalDateTime.now();
        Email email = customer.getEmail();
        LoginAttempts attempts = loginAttemptsRepository.lockByEmail(email);
        if (attempts.isLockedAt(now)) {
            return Optional.of(new TooManyLoginAttemptsException(attempts.remainingLockAt(now)));
        }

        Optional<Credential> credential = credentialRepository.lockByCustomerId(customer.getId());
        if (credential.isEmpty() || !passwordHasher.matches(currentPassword, credential.get().getPasswordHash())) {
            attempts.registerFailureAt(now);
            loginAttemptsRepository.save(attempts);
            return Optional.of(new WrongCurrentPasswordException());
        }

        loginAttemptsRepository.deleteByEmail(email);
        if (passwordHasher.matches(newPassword.getValue(), credential.get().getPasswordHash())) {
            return Optional.of(new SamePasswordException());
        }

        credential.get().changePassword(passwordHasher.hash(newPassword));
        credentialRepository.save(credential.get());
        // Before the sessions: a login from a device in progress holds the device, so this waits for it, and the
        // session that login creates is ended right below. A device token is not access, but it would let whoever
        // had the old password go on guessing outside the lock of the e-mail.
        trustedDeviceRepository.deleteAllOfCustomer(customer.getId());
        refreshTokenRepository.revokeAllOfCustomer(customer.getId(), now);
        return Optional.empty();
    }
}
