package br.com.anderson17ads.brazilbank.application.usecase.account.list;

import br.com.anderson17ads.brazilbank.domain.account.Account;
import br.com.anderson17ads.brazilbank.domain.account.AccountFactory;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import br.com.anderson17ads.brazilbank.domain.account.AccountType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListAccountUseCaseAdapterTest {

    @Mock
    private AccountRepository accountRepository;

    @Test
    void shouldReturnAllAccountsWhenCalled() {
        // given
        Account account = new AccountFactory().create(
                "3332ba32-a", new BigDecimal("500.00"), UUID.randomUUID(), AccountType.CHECKING
        );
        when(accountRepository.findAll()).thenReturn(Collections.singletonList(account));

        // when
        List<Account> result = new ListAccountUseCaseAdapter(accountRepository).execute();

        // then
        assertThat(result).containsExactly(account);
    }

    @Test
    void shouldReturnEmptyListWhenThereAreNoAccounts() {
        // given
        when(accountRepository.findAll()).thenReturn(Collections.<Account>emptyList());

        // when
        List<Account> result = new ListAccountUseCaseAdapter(accountRepository).execute();

        // then
        assertThat(result).isEmpty();
    }
}
