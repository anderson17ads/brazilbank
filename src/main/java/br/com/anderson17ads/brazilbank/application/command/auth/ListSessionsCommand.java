package br.com.anderson17ads.brazilbank.application.command.auth;

import java.util.UUID;

public record ListSessionsCommand(
        UUID customerId,
        int page,
        int size
) {
}
