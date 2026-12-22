package br.com.anderson17ads.brazilbank.application.usecase.auth.logout;

import br.com.anderson17ads.brazilbank.application.command.auth.LogoutCommand;
import br.com.anderson17ads.brazilbank.application.port.RefreshTokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Ends one session (one device). The access token already issued keeps working until it expires, a few minutes at
 * most: the client throws it away.
 */
public class LogoutUseCaseAdapter implements LogoutUseCase {
    private final RefreshTokenRepository refreshTokenRepository;
    private final CredentialRepository credentialRepository;
    private final RefreshTokenSecrets refreshTokenSecrets;
    private final UnitOfWork unitOfWork;

    public LogoutUseCaseAdapter(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            RefreshTokenSecrets refreshTokenSecrets,
            UnitOfWork unitOfWork
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.credentialRepository = credentialRepository;
        this.refreshTokenSecrets = refreshTokenSecrets;
        this.unitOfWork = unitOfWork;
    }

    /**
     * The lock on the credential makes a refresh in progress finish first: the token it is creating is then part of
     * the session, and revoked with it.
     */
    @Override
    public void execute(LogoutCommand command) {
        String tokenHash = refreshTokenSecrets.hash(command.refreshToken());
        unitOfWork.execute(() -> {
            Optional<UUID> customerId = refreshTokenRepository.findCustomerIdByTokenHash(tokenHash);
            if (customerId.isPresent()) {
                credentialRepository.lockByCustomerId(customerId.get());
                refreshTokenRepository.lockByTokenHash(tokenHash).ifPresent(token ->
                        refreshTokenRepository.revokeFamily(token.getFamilyId(), LocalDateTime.now()));
            }
            return null;
        });
    }
}
