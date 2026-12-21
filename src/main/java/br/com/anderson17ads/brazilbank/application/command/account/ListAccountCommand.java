package br.com.anderson17ads.brazilbank.application.command.account;

import java.util.UUID;

public record ListAccountCommand(
        UUID customerId,
        int page,
        int size
) {
}
