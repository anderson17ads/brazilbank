package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.transfer.TransferResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundTransferMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiHeaders;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.create.CreateTransferUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.transfer.findById.FindByIdTransferUseCase;
import br.com.anderson17ads.brazilbank.domain.transfer.Transfer;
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

    @GetMapping(ApiPaths.TRANSFER_BY_ID)
    public ResponseEntity<TransferResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(InboundTransferMapper.toResponse(findByIdTransferUseCase.execute(id)));
    }
}
