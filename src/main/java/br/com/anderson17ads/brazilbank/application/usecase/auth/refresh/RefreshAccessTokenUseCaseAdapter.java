package br.com.anderson17ads.brazilbank.application.usecase.auth.refresh;

import br.com.anderson17ads.brazilbank.application.command.auth.RefreshAccessTokenCommand;
import br.com.anderson17ads.brazilbank.application.port.AccessTokenIssuer;
import br.com.anderson17ads.brazilbank.application.port.TokenSecrets;
import br.com.anderson17ads.brazilbank.application.port.UnitOfWork;
import br.com.anderson17ads.brazilbank.application.usecase.auth.AuthTokens;
import br.com.anderson17ads.brazilbank.domain.credential.CredentialRepository;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshToken;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.credential.exception.InvalidRefreshTokenException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public class RefreshAccessTokenUseCaseAdapter implements RefreshAccessTokenUseCase {
    private final RefreshTokenRepository refreshTokenRepository;
    private final CredentialRepository credentialRepository;
    private final TokenSecrets refreshTokenSecrets;
    private final AccessTokenIssuer accessTokenIssuer;
    private final UnitOfWork unitOfWork;

    public RefreshAccessTokenUseCaseAdapter(
            RefreshTokenRepository refreshTokenRepository,
            CredentialRepository credentialRepository,
            TokenSecrets refreshTokenSecrets,
            AccessTokenIssuer accessTokenIssuer,
            UnitOfWork unitOfWork
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.credentialRepository = credentialRepository;
        this.refreshTokenSecrets = refreshTokenSecrets;
        this.accessTokenIssuer = accessTokenIssuer;
        this.unitOfWork = unitOfWork;
    }

    /**
     * As in the login, the refusal leaves the unit of work as a value and only then becomes an exception: the
     * revocation of a reused session must be saved, and an exception inside the unit of work would undo it.
     */
    @Override
    public AuthTokens execute(RefreshAccessTokenCommand command) {
        String tokenHash = refreshTokenSecrets.hash(command.refreshToken());
        Optional<AuthTokens> tokens = unitOfWork.execute(() -> refresh(tokenHash));
        return tokens.orElseThrow(InvalidRefreshTokenException::new);
    }

    private Optional<AuthTokens> refresh(String tokenHash) {
        Optional<UUID> customerId = refreshTokenRepository.findCustomerIdByTokenHash(tokenHash);
        if (customerId.isEmpty()) {
            return Optional.empty();
        }
        // The owner first, then the token: the same order as the logout and the password change
        credentialRepository.lockByCustomerId(customerId.get());
        Optional<RefreshToken> locked = refreshTokenRepository.lockByTokenHash(tokenHash);
        if (locked.isEmpty()) {
            // Deleted meanwhile by the cleanup: its session had ended
            return Optional.empty();
        }

        RefreshToken current = locked.get();
        LocalDateTime now = LocalDateTime.now();
        if (current.isUsed() && !current.isRevoked()) {
            // Used twice: the client and a thief both have it, and there is no telling which one this is.
            // Ending the session stops both; the real customer only has to log in again.
            refreshTokenRepository.revokeFamily(current.getFamilyId(), now);
            return Optional.empty();
        }
        if (!current.isUsableAt(now)) {
            return Optional.empty();
        }

        String secret = refreshTokenSecrets.generate();
        RefreshToken next = current.rotate(refreshTokenSecrets.hash(secret), now);
        refreshTokenRepository.save(current);
        refreshTokenRepository.save(next);
        return Optional.of(new AuthTokens(accessTokenIssuer.issue(current.getCustomerId(), current.getFamilyId()), secret));
    }
}
