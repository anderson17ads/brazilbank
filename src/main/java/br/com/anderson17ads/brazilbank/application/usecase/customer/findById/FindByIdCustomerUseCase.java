package br.com.anderson17ads.brazilbank.application.usecase.customer.findById;

import br.com.anderson17ads.brazilbank.application.command.customer.FindByIdCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;

public interface FindByIdCustomerUseCase {
    Customer execute(FindByIdCustomerCommand command);
}
