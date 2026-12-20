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
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import br.com.anderson17ads.brazilbank.domain.transaction.TransactionCursor;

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
        TransactionCursor after = cursor == null || cursor.trim().isEmpty() ? null : TransactionCursorCodec.decode(cursor);
        return new ListTransactionCommand(customerId, accountId, after, size);
    }

    public static CursorPageResponse<TransactionResponse> toPageResponse(CursorPage<Transaction> page, int size) {
        CursorPageResponse<TransactionResponse> response = new CursorPageResponse<>();
        response.setContent(page.map(InboundTransactionMapper::toResponse).getContent());
        response.setSize(size);
        response.setNextCursor(page.getLastIfHasNext()
                .map(last -> TransactionCursorCodec.encode(TransactionCursor.after(last)))
                .orElse(null));
        return response;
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
