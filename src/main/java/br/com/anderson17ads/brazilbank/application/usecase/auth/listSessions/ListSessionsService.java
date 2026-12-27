package br.com.anderson17ads.brazilbank.application.usecase.auth.listSessions;

import br.com.anderson17ads.brazilbank.application.command.auth.ListSessionsCommand;
import br.com.anderson17ads.brazilbank.domain.credential.ActiveSession;
import br.com.anderson17ads.brazilbank.domain.credential.RefreshTokenRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.time.LocalDateTime;

public class ListSessionsService implements ListSessionsUseCase {
    private final RefreshTokenRepository refreshTokenRepository;

    public ListSessionsService(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Override
    public PageResult<ActiveSession> execute(ListSessionsCommand command) {
        return refreshTokenRepository.findActiveSessionsOf(
                command.customerId(), LocalDateTime.now(), command.page(), command.size()
        );
    }
}
