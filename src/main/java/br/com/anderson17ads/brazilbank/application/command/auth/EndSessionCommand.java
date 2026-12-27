package br.com.anderson17ads.brazilbank.application.command.auth;

import java.util.UUID;

public record EndSessionCommand(
        UUID customerId,
        UUID sessionId
) {
}
