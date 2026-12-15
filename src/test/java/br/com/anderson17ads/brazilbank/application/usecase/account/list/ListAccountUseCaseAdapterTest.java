package br.com.anderson17ads.brazilbank.application.usecase.account.list;

import br.com.anderson17ads.brazilbank.application.command.account.ListAccountCommand;
import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListAccountUseCaseAdapterTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    @Mock
    private AccountRepository accountRepository;

    @Test
    void shouldReturnRequestedPageOfTheAccountsOfTheCustomer() {
        // given
        PageResult<Account> page = new PageResult<>(Collections.<Account>emptyList(), 2, 10, 25);
        when(accountRepository.findByCustomerId(CUSTOMER_ID, 2, 10)).thenReturn(page);

        // when
        PageResult<Account> result = new ListAccountUseCaseAdapter(accountRepository)
                .execute(new ListAccountCommand(CUSTOMER_ID, 2, 10));

        // then
        assertThat(result).isSameAs(page);
    }
}
