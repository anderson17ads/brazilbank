package br.com.anderson17ads.brazilbank.domain.customer.policy;

import br.com.anderson17ads.brazilbank.domain.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckCustomerAccessPolicyTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    private final CheckCustomerAccessPolicy policy = new CheckCustomerAccessPolicy();

    @Test
    void shouldPassWhenCustomersAskForTheirOwnData() {
        UUID sameId = UUID.fromString(CUSTOMER_ID.toString());

        assertThatCode(() -> policy.validate(CUSTOMER_ID, sameId)).doesNotThrowAnyException();
    }

    @Test
    void shouldReportTheCustomerAsNotFoundWhenTheRequesterIsSomeoneElse() {
        assertThatThrownBy(() -> policy.validate(CUSTOMER_ID, UUID.randomUUID()))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessage(String.format("Customer %s not found", CUSTOMER_ID));
    }
}
