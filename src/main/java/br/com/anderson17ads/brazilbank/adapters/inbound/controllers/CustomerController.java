package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.CursorPageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageDefaults;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.notification.NotificationResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundCustomerMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundNotificationMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.adapters.inbound.security.LoggedInCustomerId;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.notification.list.ListNotificationUseCase;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.notification.Notification;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;

@Tag(name = "Customers", description = "People who own accounts. Only your own data: any other customer answers 404")
@RequestMapping(ApiPaths.CUSTOMER)
@RestController
@Validated
public class CustomerController {
    private final CreateCustomerUseCase createCustomerUseCase;
    private final FindByIdCustomerUseCase findByIdCustomerUseCase;
    private final ListNotificationUseCase listNotificationUseCase;

    public CustomerController(
            CreateCustomerUseCase createCustomerUseCase,
            FindByIdCustomerUseCase findByIdCustomerUseCase,
            ListNotificationUseCase listNotificationUseCase
    ) {
        this.createCustomerUseCase = createCustomerUseCase;
        this.findByIdCustomerUseCase = findByIdCustomerUseCase;
        this.listNotificationUseCase = listNotificationUseCase;
    }

    @Operation(summary = "Create a customer", description = "Public: this is how a customer gets the password used to "
            + "log in. Each address may create 10 customers per hour.")
    @ApiResponse(responseCode = "201", description = "Customer created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "422", description = "Invalid or already registered e-mail or CPF, birth date in the future, or weak password")
    @ApiResponse(responseCode = "429", description = "Too many customers created from this address. The Retry-After "
            + "header says how many seconds are left")
    @SecurityRequirements
    @PostMapping
    public ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerRequest request) {
        Customer created = createCustomerUseCase.execute(
                InboundCustomerMapper.toCommand(request)
        );

        URI location = URI.create(String.format("%s/%s",
                ApiPaths.CUSTOMER,
                created.getId()
        ));

        return ResponseEntity
                .created(location)
                .body(InboundCustomerMapper.toResponse(created));
    }

    @Operation(summary = "Find a customer by id")
    @ApiResponse(responseCode = "200", description = "Customer found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Customer not found")
    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> findById(@LoggedInCustomerId UUID requesterId, @PathVariable UUID id) {
        CustomerResponse response = InboundCustomerMapper.toResponse(
                findByIdCustomerUseCase.execute(InboundCustomerMapper.toFindByIdCommand(requesterId, id))
        );

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "List notifications of a customer, newest first",
            description = "Notifications are created in the background: they may take a few seconds to appear after a "
                    + "transfer. Paged by cursor, like the statement: to get the next page, send the `next_cursor` of the "
                    + "response as `cursor`. It is null on the last page.")
    @ApiResponse(responseCode = "200", description = "Page of notifications", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Customer not found")
    @GetMapping(ApiPaths.CUSTOMER_NOTIFICATIONS)
    public ResponseEntity<CursorPageResponse<NotificationResponse>> listNotifications(
            @LoggedInCustomerId UUID requesterId,
            @PathVariable UUID id,
            @Parameter(description = "The `next_cursor` of the previous page. Empty for the first page.")
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        CursorPage<Notification> notifications = listNotificationUseCase.execute(
                InboundNotificationMapper.toListCommand(requesterId, id, cursor, size)
        );

        return ResponseEntity.ok(InboundNotificationMapper.toPageResponse(notifications, size));
    }
}
