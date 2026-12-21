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

        return new AccountResponse(
                account.getId(),
                account.getNumber().getValue(),
                account.getBalance().getAmount(),
                account.getCustomerId(),
                account.getType(),
                account.getCreatedAt(),
                account.getUpdatedAt(),
                account.getDeletedAt()
        );
    }

    public static ListAccountCommand toListCommand(UUID customerId, int page, int size) {
        return new ListAccountCommand(customerId, page, size);
    }

    public static CloseAccountCommand toCloseCommand(UUID customerId, UUID accountId) {
        return new CloseAccountCommand(customerId, accountId);
    }

    public static CreateAccountCommand toCommand(UUID customerId, AccountRequest request) {
        return new CreateAccountCommand(
                request.balance(),
                customerId,
                request.type()
        );
    }
}
