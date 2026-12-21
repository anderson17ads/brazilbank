package br.com.anderson17ads.brazilbank.application.command.customer;

import java.util.UUID;

public record FindByIdCustomerCommand(
        UUID requesterId,
        UUID customerId
) {
}
