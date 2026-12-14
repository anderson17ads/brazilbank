package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundTransferMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiHeaders;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.findById.FindByIdTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import javax.validation.Valid;
import java.net.URI;
import java.util.UUID;

@Tag(name = "Transfers", description = "Money moved between two accounts")
@RequestMapping(ApiPaths.TRANSFER)
@RestController
public class TransferController {
    private final CreateTransferUseCase createTransferUseCase;
    private final FindByIdTransferUseCase findByIdTransferUseCase;

    public TransferController(
            CreateTransferUseCase createTransferUseCase,
            FindByIdTransferUseCase findByIdTransferUseCase
    ) {
        this.createTransferUseCase = createTransferUseCase;
        this.findByIdTransferUseCase = findByIdTransferUseCase;
    }

    @Operation(summary = "Transfer between accounts",
            description = "Repeating a request with the same `Idempotency-Key` (a UUID you generate) returns the original transfer instead of moving the money again.")
    @ApiResponse(responseCode = "201", description = "Transfer made", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Source or target account not found")
    @ApiResponse(responseCode = "422", description = "Same account on both sides, invalid amount, insufficient balance, closed account, or key already used for a different operation")
    @PostMapping
    public ResponseEntity<TransferResponse> create(
            @RequestHeader(ApiHeaders.IDEMPOTENCY_KEY) UUID idempotencyKey,
            @Valid @RequestBody TransferRequest request
    ) {
        Transfer transfer = createTransferUseCase.execute(InboundTransferMapper.toCommand(request, idempotencyKey));

        URI location = UriComponentsBuilder
                .fromPath(ApiPaths.TRANSFER + ApiPaths.TRANSFER_BY_ID)
                .buildAndExpand(transfer.getId())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(InboundTransferMapper.toResponse(transfer));
    }

    @Operation(summary = "Find a transfer by id")
    @ApiResponse(responseCode = "200", description = "Transfer found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Transfer not found")
    @GetMapping(ApiPaths.TRANSFER_BY_ID)
    public ResponseEntity<TransferResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(InboundTransferMapper.toResponse(findByIdTransferUseCase.execute(id)));
    }
}
