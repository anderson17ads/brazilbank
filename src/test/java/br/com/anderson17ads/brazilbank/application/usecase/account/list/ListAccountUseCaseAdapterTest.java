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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListAccountUseCaseAdapterTest {

    @Mock
    private AccountRepository accountRepository;

    @Test
    void shouldReturnRequestedPageWhenCalled() {
        // given
        PageResult<Account> page = new PageResult<>(Collections.<Account>emptyList(), 2, 10, 25);
        when(accountRepository.findAll(2, 10)).thenReturn(page);

        // when
        PageResult<Account> result = new ListAccountUseCaseAdapter(accountRepository).execute(new ListAccountCommand(2, 10));

        // then
        assertThat(result).isSameAs(page);
    }
}
