package br.com.anderson17ads.brazilbank.application.usecase.auth.requestPasswordReset;

import br.com.anderson17ads.brazilbank.application.command.auth.RequestPasswordResetCommand;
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
 * <p>
 * Only records that an e-mail is due: the code is made and sent later, by
 * {@link br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets.DeliverPasswordResetEmailsUseCase}.
 * So the answer never waits for the mail server (whose time would tell who is a customer), and an e-mail is never
 * lost in a crash: it waits in the database.
 */
public class RequestPasswordResetUseCaseAdapter implements RequestPasswordResetUseCase {
    private final CustomerRepository customerRepository;
    private final PasswordResetRepository passwordResetRepository;
    private final UnitOfWork unitOfWork;

    public RequestPasswordResetUseCaseAdapter(
            CustomerRepository customerRepository,
            PasswordResetRepository passwordResetRepository,
            UnitOfWork unitOfWork
    ) {
        this.customerRepository = customerRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void execute(RequestPasswordResetCommand command) {
        Email email = Email.of(command.email());
        Optional<Customer> customer = customerRepository.findByEmail(email);
        if (customer.isEmpty()) {
            return;
        }
        unitOfWork.execute(() -> request(customer.get().getId()));
    }

    /**
     * The customer is locked first: the first request has no row of its own to lock yet, and two at the same time
     * would both insert one. A request less than a minute after the last one changes nothing.
     */
    private Void request(UUID customerId) {
        LocalDateTime now = LocalDateTime.now();
        customerRepository.lockById(customerId);
        Optional<PasswordReset> current = passwordResetRepository.lockByCustomerId(customerId);
        if (current.isEmpty() || current.get().canBeReplacedAt(now)) {
            passwordResetRepository.save(PasswordReset.request(customerId, now));
        }
        return null;
    }
}
