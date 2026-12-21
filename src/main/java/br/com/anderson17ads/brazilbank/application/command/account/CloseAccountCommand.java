package br.com.anderson17ads.brazilbank.application.command.account;

import java.util.UUID;

public record CloseAccountCommand(
        UUID customerId,
        UUID accountId
) {
}
