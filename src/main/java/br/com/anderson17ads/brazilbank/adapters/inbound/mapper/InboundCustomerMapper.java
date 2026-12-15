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

        CustomerResponse response = new CustomerResponse();
        response.setId(customer.getId());
        response.setName(customer.getName());
        response.setEmail(customer.getEmail().getValue());
        response.setDocument(customer.getDocument().getValue());
        response.setPhone(customer.getPhone());
        response.setBirthDate(customer.getBirthDate());
        response.setCreatedAt(customer.getCreatedAt());
        response.setUpdatedAt(customer.getUpdatedAt());
        response.setDeletedAt(customer.getDeletedAt());

        return response;
    }

    public static FindByIdCustomerCommand toFindByIdCommand(UUID requesterId, UUID customerId) {
        return new FindByIdCustomerCommand(requesterId, customerId);
    }

    public static CreateCustomerCommand toCommand(CustomerRequest request) {
        return new CreateCustomerCommand(
                request.getName(),
                request.getEmail(),
                request.getDocument(),
                request.getPhone(),
                request.getBirthDate(),
                request.getPassword()
        );
    }
}
