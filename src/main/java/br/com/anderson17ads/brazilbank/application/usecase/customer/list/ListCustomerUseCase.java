package br.com.anderson17ads.brazilbank.application.usecase.customer.list;

import br.com.anderson17ads.brazilbank.application.command.customer.ListCustomerCommand;
import br.com.anderson17ads.brazilbank.domain.customer.Customer;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

public interface ListCustomerUseCase {
    PageResult<Customer> execute(ListCustomerCommand command);
}
