package br.com.anderson17ads.brazilbank.application.usecase.account.close;

import java.util.UUID;

public interface CloseAccountUseCase {
    void execute(UUID accountId);
}
