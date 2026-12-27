package br.com.anderson17ads.brazilbank.application.usecase.auth.endSession;

import br.com.anderson17ads.brazilbank.application.command.auth.EndSessionCommand;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.SessionNotFoundException;

import java.time.LocalDateTime;

public class EndSessionService implements EndSessionUseCase {
    private final RefreshTokenRepository refreshTokenRepository;
    private final CredentialRepository credentialRepository;
    private final UnitOfWork unitOfWork;

    public EndSessionService(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            UnitOfWork unitOfWork
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.credentialRepository = credentialRepository;
        this.unitOfWork = unitOfWork;
    }

    /**
     * The credential first, as in the logout: a refresh of this session in progress finishes before, and the token it
     * creates is revoked with the others. A session of someone else answers as one that does not exist, and so does
     * one that has already ended. Nothing is written before the refusal, so it can be thrown inside the unit of work.
     */
    @Override
    public void execute(EndSessionCommand command) {
        unitOfWork.execute(() -> {
            credentialRepository.lockByCustomerId(command.customerId());
            LocalDateTime now = LocalDateTime.now();
            if (!refreshTokenRepository.isActiveSessionOf(command.customerId(), command.sessionId(), now)) {
                throw new SessionNotFoundException(command.sessionId());
            }
            refreshTokenRepository.revokeFamily(command.sessionId(), now);
            return null;
        });
    }
}
