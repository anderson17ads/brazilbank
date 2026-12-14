package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountResponse;
import br.com.anderson17ads.brazilbank.application.command.account.CreateAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.domain.account.Account;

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

    public static ListAccountCommand toListCommand(int page, int size) {
        return new ListAccountCommand(page, size);
    }

    public static CreateAccountCommand toCommand(AccountRequest request) {
        return new CreateAccountCommand(
                request.getBalance(),
                request.getCustomerId(),
                request.getType()
        );
    }
}
