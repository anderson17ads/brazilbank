package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.CursorPageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageDefaults;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.AccountResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.DepositRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.account.WithdrawalRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transaction.TransactionResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundAccountMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundPageMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundTransactionMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiHeaders;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;

@Tag(name = "Accounts", description = "Opening, balance operations, statement and closing. Only your own accounts: any other answers 404")
@RequestMapping(ApiPaths.ACCOUNT)
@RestController
@Validated
public class AccountController {
    private final CreateAccountUseCase createAccountUseCase;
    private final ListAccountUseCase listAccountUseCase;
    private final DepositAccountUseCase depositAccountUseCase;
    private final WithdrawAccountUseCase withdrawAccountUseCase;
    private final ListTransactionUseCase listTransactionUseCase;
    private final FindByIdTransactionUseCase findByIdTransactionUseCase;
    private final CloseAccountUseCase closeAccountUseCase;

    public AccountController(
            CreateAccountUseCase createAccountUseCase,
            ListAccountUseCase listAccountUseCase,
            DepositAccountUseCase depositAccountUseCase,
            WithdrawAccountUseCase withdrawAccountUseCase,
            ListTransactionUseCase listTransactionUseCase,
            FindByIdTransactionUseCase findByIdTransactionUseCase,
            CloseAccountUseCase closeAccountUseCase
    ) {
        this.createAccountUseCase = createAccountUseCase;
        this.listAccountUseCase = listAccountUseCase;
        this.depositAccountUseCase = depositAccountUseCase;
        this.withdrawAccountUseCase = withdrawAccountUseCase;
        this.listTransactionUseCase = listTransactionUseCase;
        this.findByIdTransactionUseCase = findByIdTransactionUseCase;
        this.closeAccountUseCase = closeAccountUseCase;
    }

    @Operation(summary = "Open an account", description = "The account belongs to the logged-in customer.")
    @ApiResponse(responseCode = "201", description = "Account opened", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "422", description = "Invalid initial balance, or the customer already has the maximum of open accounts")
    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @LoggedInCustomerId UUID customerId,
            @Valid @RequestBody AccountRequest request
    ) {
        Account created = createAccountUseCase.execute(
                InboundAccountMapper.toCommand(customerId, request)
        );

        URI location = URI.create(String.format("%s/%s", ApiPaths.ACCOUNT, created.getId()));

        return ResponseEntity
                .created(location)
                .body(InboundAccountMapper.toResponse(created));
    }

    @Operation(summary = "List your accounts, newest first")
    @ApiResponse(responseCode = "200", description = "Page of accounts", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<PageResponse<AccountResponse>> listAll(
            @LoggedInCustomerId UUID customerId,
            @RequestParam(defaultValue = PageDefaults.FIRST_PAGE)
            @Min(value = 0, message = PageDefaults.PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        PageResult<Account> accounts = listAccountUseCase.execute(InboundAccountMapper.toListCommand(customerId, page, size));

        return ResponseEntity.ok(InboundPageMapper.toResponse(accounts, InboundAccountMapper::toResponse));
    }

    @Operation(summary = "Deposit into an account",
            description = "Repeating a request with the same `Idempotency-Key` (a UUID you generate) returns the original transaction instead of depositing again.")
    @ApiResponse(responseCode = "201", description = "Deposit made", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Account not found")
    @ApiResponse(responseCode = "422", description = "Invalid amount, closed account, or key already used for a different operation")
    @PostMapping(ApiPaths.ACCOUNT_DEPOSITS)
    public ResponseEntity<TransactionResponse> deposit(
            @LoggedInCustomerId UUID customerId,
            @PathVariable UUID id,
            @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) UUID idempotencyKey,
            @Valid @RequestBody DepositRequest request
    ) {
        Transaction transaction = depositAccountUseCase.execute(
                InboundTransactionMapper.toDepositCommand(customerId, id, request, idempotencyKey)
        );

        return ResponseEntity
                .created(transactionLocation(transaction))
                .body(InboundTransactionMapper.toResponse(transaction));
    }

    @Operation(summary = "Withdraw from an account",
            description = "Repeating a request with the same `Idempotency-Key` (a UUID you generate) returns the original transaction instead of withdrawing again.")
    @ApiResponse(responseCode = "201", description = "Withdrawal made", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Account not found")
    @ApiResponse(responseCode = "422", description = "Invalid amount, insufficient balance, closed account, or key already used for a different operation")
    @PostMapping(ApiPaths.ACCOUNT_WITHDRAWALS)
    public ResponseEntity<TransactionResponse> withdraw(
            @LoggedInCustomerId UUID customerId,
            @PathVariable UUID id,
            @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) UUID idempotencyKey,
            @Valid @RequestBody WithdrawalRequest request
    ) {
        Transaction transaction = withdrawAccountUseCase.execute(
                InboundTransactionMapper.toWithdrawCommand(customerId, id, request, idempotencyKey)
        );

        return ResponseEntity
                .created(transactionLocation(transaction))
                .body(InboundTransactionMapper.toResponse(transaction));
    }

    @Operation(summary = "Account statement, newest first",
            description = "Paged by cursor: the first request has no `cursor`; to get the next page, send the `next_cursor` "
                    + "of the response as `cursor`. It is null on the last page. A transaction made while paging never "
                    + "makes a page repeat or skip rows.")
    @ApiResponse(responseCode = "200", description = "Page of transactions", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Account not found")
    @GetMapping(ApiPaths.ACCOUNT_TRANSACTIONS)
    public ResponseEntity<CursorPageResponse<TransactionResponse>> listTransactions(
            @LoggedInCustomerId UUID customerId,
            @PathVariable UUID id,
            @Parameter(description = "The `next_cursor` of the previous page. Empty for the first page.")
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        CursorPage<Transaction> transactions = listTransactionUseCase.execute(
                InboundTransactionMapper.toListCommand(customerId, id, cursor, size)
        );

        return ResponseEntity.ok(InboundTransactionMapper.toPageResponse(transactions, size));
    }

    @Operation(summary = "Find a transaction of an account")
    @ApiResponse(responseCode = "200", description = "Transaction found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Transaction not found in this account")
    @GetMapping(ApiPaths.ACCOUNT_TRANSACTION)
    public ResponseEntity<TransactionResponse> findTransaction(
            @LoggedInCustomerId UUID customerId,
            @PathVariable UUID id,
            @PathVariable UUID transactionId
    ) {
        Transaction transaction = findByIdTransactionUseCase.execute(
                InboundTransactionMapper.toFindByIdCommand(customerId, id, transactionId)
        );

        return ResponseEntity.ok(InboundTransactionMapper.toResponse(transaction));
    }

    @Operation(summary = "Close an account",
            description = "The history is kept: the statement of a closed account is still available.")
    @ApiResponse(responseCode = "204", description = "Account closed")
    @ApiResponse(responseCode = "404", description = "Account not found")
    @ApiResponse(responseCode = "422", description = "The account still has balance, or is already closed")
    @DeleteMapping(ApiPaths.ACCOUNT_BY_ID)
    public ResponseEntity<Void> close(@LoggedInCustomerId UUID customerId, @PathVariable UUID id) {
        closeAccountUseCase.execute(InboundAccountMapper.toCloseCommand(customerId, id));
        return ResponseEntity.noContent().build();
    }

    private static URI transactionLocation(Transaction transaction) {
        return UriComponentsBuilder
                .fromPath(ApiPaths.ACCOUNT + ApiPaths.ACCOUNT_TRANSACTION)
                .buildAndExpand(transaction.getAccountId(), transaction.getId())
                .toUri();
    }
}
