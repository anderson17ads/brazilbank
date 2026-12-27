package br.com.anderson17ads.brazilbank.application.usecase.auth.deliverPasswordResets;

import br.com.anderson17ads.brazilbank.application.port.PasswordResetCodes;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmail;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetEmailQueue;
import br.com.anderson17ads.brazilbank.application.port.PasswordResetSender;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordReset;
import br.com.anderson17ads.brazilbank.domain.credential.PasswordResetRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.customer.CustomerRepository;
import br.com.anderson17ads.brazilbank.domain.customer.Email;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Each e-mail in three steps, and the mail server is never waited for inside a unit of work (it would hold the lock
 * and a database connection meanwhile):
 * <ol>
 *     <li>the code is made and hashed (slow, on purpose), out of the unit of work;</li>
 *     <li>the request is locked and, if still due, gets the code and the time of the next try;</li>
 *     <li>the e-mail is sent and, once accepted, the request is marked as delivered.</li>
 * </ol>
 * A failure (or a crash) between 2 and 3 leaves the request due again after {@link PasswordReset#DELIVERY_RETRY_INTERVAL},
 * with a new code. If the e-mail left but the mark did not, the customer gets two: the second code replaces the first.
 * An e-mail may arrive twice, but is never lost.
 */
public class DeliverPasswordResetEmailsUseCaseAdapter implements DeliverPasswordResetEmailsUseCase {
    static final int BATCH_SIZE = 20;

    private final PasswordResetEmailQueue passwordResetEmailQueue;
    private final PasswordResetRepository passwordResetRepository;
    private final CustomerRepository customerRepository;
    private final PasswordResetCodes passwordResetCodes;
    private final PasswordResetSender passwordResetSender;
    private final UnitOfWork unitOfWork;

    public DeliverPasswordResetEmailsUseCaseAdapter(
            PasswordResetEmailQueue passwordResetEmailQueue,
            PasswordResetRepository passwordResetRepository,
            CustomerRepository customerRepository,
            PasswordResetCodes passwordResetCodes,
            PasswordResetSender passwordResetSender,
            UnitOfWork unitOfWork
    ) {
        this.passwordResetEmailQueue = passwordResetEmailQueue;
        this.passwordResetRepository = passwordResetRepository;
        this.customerRepository = customerRepository;
        this.passwordResetCodes = passwordResetCodes;
        this.passwordResetSender = passwordResetSender;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public int execute() {
        List<PasswordResetEmail> due = passwordResetEmailQueue.findDue(LocalDateTime.now(), BATCH_SIZE);
        due.forEach(this::deliver);
        return due.size();
    }

    private void deliver(PasswordResetEmail email) {
        String code = passwordResetCodes.generate();
        String codeHash = passwordResetCodes.hash(code);

        Optional<Email> to = unitOfWork.execute(() -> start(email, codeHash));
        if (to.isEmpty()) {
            return;
        }
        if (passwordResetSender.send(to.get(), code, PasswordReset.VALIDITY, email.traceParent())) {
            unitOfWork.execute(() -> markDelivered(email));
        }
    }

    /**
     * Another instance may have started the same e-mail, or the customer asked again in the meantime: then this one
     * is not sent.
     *
     * @return where to send the code, when this try goes ahead
     */
    private Optional<Email> start(PasswordResetEmail email, String codeHash) {
        LocalDateTime now = LocalDateTime.now();
        Optional<PasswordReset> request = sameRequest(email).filter(reset -> reset.isDueForDeliveryAt(now));
        if (request.isEmpty()) {
            return Optional.empty();
        }
        request.get().startDeliveryAt(codeHash, now);
        passwordResetRepository.save(request.get());
        return customerRepository.findById(email.customerId()).map(Customer::getEmail);
    }

    /**
     * A request that replaced this one in the meantime has its own e-mail: it is left alone.
     */
    private Void markDelivered(PasswordResetEmail email) {
        sameRequest(email).ifPresent(request -> {
            request.markDeliveredAt(LocalDateTime.now());
            passwordResetRepository.save(request);
        });
        return null;
    }

    private Optional<PasswordReset> sameRequest(PasswordResetEmail email) {
        UUID customerId = email.customerId();
        return passwordResetRepository.lockByCustomerId(customerId)
                .filter(request -> request.wasRequestedAt(email.requestedAt()));
    }
}
