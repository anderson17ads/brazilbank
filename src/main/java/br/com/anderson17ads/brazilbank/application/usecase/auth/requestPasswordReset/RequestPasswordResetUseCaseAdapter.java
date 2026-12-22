package br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset;

import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Works for a customer registered before passwords existed too: the reset creates the credential.
 */
public class RequestPasswordResetUseCaseAdapter implements RequestPasswordResetUseCase {
    private final CustomerRepository customerRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final PasswordResetCodes passwordResetCodes;
    private final PasswordResetSender passwordResetSender;
    private final UnitOfWork unitOfWork;

    public RequestPasswordResetUseCaseAdapter(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordResetSender passwordResetSender,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.passwordResetCodes = passwordResetCodes;
        this.passwordResetSender = passwordResetSender;
        this.unitOfWork = unitOfWork;
    }

    /**
     * The code is made and hashed (slow, on purpose) for any e-mail, customer or not, and the message leaves after
     * the answer: the time of the answer reveals nothing. The message is sent only after the code is saved, so a code
     * that arrives always works.
     */
    @Override
    public void execute(RequestPasswordResetCommand command) {
        Email email = Email.of(command.email());
        String code = passwordResetCodes.generate();
        String codeHash = passwordResetCodes.hash(code);

        Optional<Customer> customer = customerRepository.findByEmail(email);
        if (customer.isEmpty()) {
            return;
        }
        boolean requested = unitOfWork.execute(() -> request(customer.get().getId(), codeHash));
        if (requested) {
            passwordResetSender.send(email, code, PasswordReset.VALIDITY);
        }
    }

    /**
     * The customer is locked first: the first request has no row of its own to lock yet, and two at the same time
     * would both insert one.
     *
     * @return whether a new code was saved (false when the last one was asked less than a minute ago)
     */
    private boolean request(UUID customerId, String codeHash) {
        LocalDateTime now = LocalDateTime.now();
        customerRepository.lockById(customerId);
        Optional<PasswordReset> current = passwordResetRepository.lockByCustomerId(customerId);
        if (current.isPresent() && !current.get().canBeReplacedAt(now)) {
            return false;
        }
        passwordResetRepository.save(PasswordReset.request(customerId, codeHash, now));
        return true;
    }
}
