package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountResponse;
import br.com.anderson17ads.brazilbank.application.command.account.CloseAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.domain.account.Account;

import java.util.UUID;

public class InboundAccountMapper {
    public static AccountResponse toResponse(Account account) {
        if (account == null) {
            return null;
        }

        AccountResponse response = new AccountResponse();
        response.setId(account.getId());
        response.setNumber(account.getNumber().getValue());
        response.setBalance(account.getBalance().getAmount());
        response.setCustomerId(account.getCustomerId());
        response.setType(account.getType());
        response.setCreatedAt(account.getCreatedAt());
        response.setUpdatedAt(account.getUpdatedAt());
        response.setDeletedAt(account.getDeletedAt());

        return response;
    }

    public static ListAccountCommand toListCommand(UUID customerId, int page, int size) {
        return new ListAccountCommand(customerId, page, size);
    }

    public static CloseAccountCommand toCloseCommand(UUID customerId, UUID accountId) {
        return new CloseAccountCommand(customerId, accountId);
    }

    public static CreateAccountCommand toCommand(UUID customerId, AccountRequest request) {
        return new CreateAccountCommand(
                request.getBalance(),
                customerId,
                request.getType()
        );
    }
}
