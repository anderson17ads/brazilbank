package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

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
import br.com.anderson17ads.brazilbank.application.usecase.account.close.CloseAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.create.CreateAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.deposit.DepositAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.list.ListAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.account.withdraw.WithdrawAccountUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.findById.FindByIdTransactionUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transaction.list.ListTransactionUseCase;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import br.com.anderson17ads.brazilbank.domain.transaction.Transaction;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;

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

    @PostMapping
    public ResponseEntity<AccountResponse> create(@Valid @RequestBody AccountRequest request) {
        Account created = createAccountUseCase.execute(
                InboundAccountMapper.toCommand(request)
        );

        URI location = URI.create(String.format("%s/%s", ApiPaths.ACCOUNT, created.getId()));

        return ResponseEntity
                .created(location)
                .body(InboundAccountMapper.toResponse(created));
    }

    @GetMapping
    public ResponseEntity<PageResponse<AccountResponse>> listAll(
            @RequestParam(defaultValue = PageDefaults.FIRST_PAGE)
            @Min(value = 0, message = PageDefaults.PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        PageResult<Account> accounts = listAccountUseCase.execute(InboundAccountMapper.toListCommand(page, size));

        return ResponseEntity.ok(InboundPageMapper.toResponse(accounts, InboundAccountMapper::toResponse));
    }

    @PostMapping(ApiPaths.ACCOUNT_DEPOSITS)
    public ResponseEntity<TransactionResponse> deposit(
            @PathVariable UUID id,
            @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) UUID idempotencyKey,
            @Valid @RequestBody DepositRequest request
    ) {
        Transaction transaction = depositAccountUseCase.execute(
                InboundTransactionMapper.toDepositCommand(id, request, idempotencyKey)
        );

        return ResponseEntity
                .created(transactionLocation(transaction))
                .body(InboundTransactionMapper.toResponse(transaction));
    }

    @PostMapping(ApiPaths.ACCOUNT_WITHDRAWALS)
    public ResponseEntity<TransactionResponse> withdraw(
            @PathVariable UUID id,
            @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) UUID idempotencyKey,
            @Valid @RequestBody WithdrawalRequest request
    ) {
        Transaction transaction = withdrawAccountUseCase.execute(
                InboundTransactionMapper.toWithdrawCommand(id, request, idempotencyKey)
        );

        return ResponseEntity
                .created(transactionLocation(transaction))
                .body(InboundTransactionMapper.toResponse(transaction));
    }

    @GetMapping(ApiPaths.ACCOUNT_TRANSACTIONS)
    public ResponseEntity<PageResponse<TransactionResponse>> listTransactions(
            @PathVariable UUID id,
            @RequestParam(defaultValue = PageDefaults.FIRST_PAGE)
            @Min(value = 0, message = PageDefaults.PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        PageResult<Transaction> transactions = listTransactionUseCase.execute(
                InboundTransactionMapper.toListCommand(id, page, size)
        );

        return ResponseEntity.ok(InboundPageMapper.toResponse(transactions, InboundTransactionMapper::toResponse));
    }

    @GetMapping(ApiPaths.ACCOUNT_TRANSACTION)
    public ResponseEntity<TransactionResponse> findTransaction(
            @PathVariable UUID id,
            @PathVariable UUID transactionId
    ) {
        Transaction transaction = findByIdTransactionUseCase.execute(
                InboundTransactionMapper.toFindByIdCommand(id, transactionId)
        );

        return ResponseEntity.ok(InboundTransactionMapper.toResponse(transaction));
    }

    @DeleteMapping(ApiPaths.ACCOUNT_BY_ID)
    public ResponseEntity<Void> close(@PathVariable UUID id) {
        closeAccountUseCase.execute(id);
        return ResponseEntity.noContent().build();
    }

    private static URI transactionLocation(Transaction transaction) {
        return UriComponentsBuilder
                .fromPath(ApiPaths.ACCOUNT + ApiPaths.ACCOUNT_TRANSACTION)
                .buildAndExpand(transaction.getAccountId(), transaction.getId())
                .toUri();
    }
}
