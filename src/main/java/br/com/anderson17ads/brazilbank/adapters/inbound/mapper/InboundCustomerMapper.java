package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerRequest;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.customer.CustomerResponse;
import br.com.anderson17ads.brazilbank.application.command.customer.CreateCustomerCommand;
import br.com.anderson17ads.brazilbank.application.command.customer.FindByIdCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;

import java.util.UUID;

public class InboundCustomerMapper {
    public static CustomerResponse toResponse(Customer customer) {
        if (customer == null) {
            return null;
        }

        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getEmail().getValue(),
                customer.getDocument().getValue(),
                customer.getPhone(),
                customer.getBirthDate(),
                customer.getCreatedAt(),
                customer.getUpdatedAt(),
                customer.getDeletedAt()
        );
    }

    public static FindByIdCustomerCommand toFindByIdCommand(UUID requesterId, UUID customerId) {
        return new FindByIdCustomerCommand(requesterId, customerId);
    }

    public static CreateCustomerCommand toCommand(CustomerRequest request) {
        return new CreateCustomerCommand(
                request.name(),
                request.email(),
                request.document(),
                request.phone(),
                request.birthDate(),
                request.password()
        );
    }
}
