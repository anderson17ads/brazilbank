package br.com.anderson17ads.brazilbank.application.command.customer;

import java.util.UUID;

public class FindByIdCustomerCommand {
    private final UUID requesterId;
    private final UUID customerId;

    public FindByIdCustomerCommand(UUID requesterId, UUID customerId) {
        this.requesterId = requesterId;
        this.customerId = customerId;
    }

    public UUID getRequesterId() {
        return requesterId;
    }

    public UUID getCustomerId() {
        return customerId;
    }
}
