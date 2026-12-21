package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.CursorPageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.DepositRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.WithdrawalRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transaction.TransactionResponse;
import br.com.anderson17ads.brazilbank.application.command.account.DepositAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.account.WithdrawAccountCommand;
import br.com.anderson17ads.brazilbank.application.command.transaction.FindByIdTransactionCommand;
import br.com.anderson17ads.brazilbank.application.command.transaction.ListTransactionCommand;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;

import java.util.UUID;

public class InboundTransactionMapper {
    public static DepositAccountCommand toDepositCommand(
            UUID customerId,
            UUID accountId,
            DepositRequest request,
            UUID idempotencyKey
    ) {
        return new DepositAccountCommand(customerId, accountId, request.getAmount(), idempotencyKey);
    }

    public static WithdrawAccountCommand toWithdrawCommand(
            UUID customerId,
            UUID accountId,
            WithdrawalRequest request,
            UUID idempotencyKey
    ) {
        return new WithdrawAccountCommand(customerId, accountId, request.getAmount(), idempotencyKey);
    }

    public static FindByIdTransactionCommand toFindByIdCommand(UUID customerId, UUID accountId, UUID transactionId) {
        return new FindByIdTransactionCommand(customerId, accountId, transactionId);
    }

    /**
     * @param cursor the next_cursor of the previous page; null or empty for the first page
     */
    public static ListTransactionCommand toListCommand(UUID customerId, UUID accountId, String cursor, int size) {
        return new ListTransactionCommand(customerId, accountId, InboundPageMapper.toCursor(cursor), size);
    }

    public static CursorPageResponse<TransactionResponse> toPageResponse(CursorPage<Transaction> page, int size) {
        return InboundPageMapper.toResponse(
                page, size, InboundTransactionMapper::toResponse, InboundTransactionMapper::positionOf
        );
    }

    private static PageCursor positionOf(Transaction transaction) {
        return PageCursor.of(transaction.getCreatedAt(), transaction.getId());
    }

    public static TransactionResponse toResponse(Transaction transaction) {
        TransactionResponse response = new TransactionResponse();
        response.setId(transaction.getId());
        response.setAccountId(transaction.getAccountId());
        response.setType(transaction.getType());
        response.setAmount(transaction.getAmount().getAmount());
        response.setBalanceAfter(transaction.getBalanceAfter().getAmount());
        response.setCreatedAt(transaction.getCreatedAt());
        response.setTransferId(transaction.getTransferId());
        response.setYieldDate(transaction.getYieldDate());
        return response;
    }
}
