package br.com.anderson17ads.brazilbank.adapters.inbound.controllers;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageDefaults;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundCustomerMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.mapper.InboundPageMapper;
import br.com.anderson17ads.brazilbank.adapters.inbound.paths.ApiPaths;
import br.com.anderson17ads.brazilbank.application.usecase.customer.create.CreateCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.findById.FindByIdCustomerUseCase;
import br.com.anderson17ads.brazilbank.application.usecase.customer.list.ListCustomerUseCase;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;

@Tag(name = "Customers", description = "People who own accounts")
@RequestMapping(ApiPaths.CUSTOMER)
@RestController
@Validated
public class CustomerController {
    private final CreateCustomerUseCase createCustomerUseCase;
    private final ListCustomerUseCase listCustomerUseCase;
    private final FindByIdCustomerUseCase findByIdCustomerUseCase;

    public CustomerController(
            CreateCustomerUseCase createCustomerUseCase,
            ListCustomerUseCase listCustomerUseCase,
            FindByIdCustomerUseCase findByIdCustomerUseCase
    ) {
        this.createCustomerUseCase = createCustomerUseCase;
        this.listCustomerUseCase = listCustomerUseCase;
        this.findByIdCustomerUseCase = findByIdCustomerUseCase;
    }

    @Operation(summary = "Create a customer")
    @ApiResponse(responseCode = "201", description = "Customer created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "422", description = "Invalid or already registered e-mail or CPF, or birth date in the future")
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

    @Operation(summary = "List customers, newest first")
    @ApiResponse(responseCode = "200", description = "Page of customers", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<PageResponse<CustomerResponse>> listAll(
            @RequestParam(defaultValue = PageDefaults.FIRST_PAGE)
            @Min(value = 0, message = PageDefaults.PAGE_MESSAGE) int page,
            @RequestParam(defaultValue = PageDefaults.DEFAULT_SIZE)
            @Min(value = PageDefaults.MIN_SIZE, message = PageDefaults.MIN_SIZE_MESSAGE)
            @Max(value = PageDefaults.MAX_SIZE, message = PageDefaults.MAX_SIZE_MESSAGE) int size
    ) {
        PageResult<Customer> customers = listCustomerUseCase.execute(InboundCustomerMapper.toListCommand(page, size));

        return ResponseEntity.ok(InboundPageMapper.toResponse(customers, InboundCustomerMapper::toResponse));
    }

    @Operation(summary = "Find a customer by id")
    @ApiResponse(responseCode = "200", description = "Customer found", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "Customer not found")
    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> findById(@PathVariable UUID id) {
        CustomerResponse response = InboundCustomerMapper.toResponse(
                findByIdCustomerUseCase.execute(id)
        );

        return ResponseEntity.ok(response);
    }
}
