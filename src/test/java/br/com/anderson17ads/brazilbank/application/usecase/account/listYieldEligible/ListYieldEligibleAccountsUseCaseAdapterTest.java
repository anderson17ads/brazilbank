package br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible;

import br.com.anderson17ads.brazilbank.application.command.account.ListYieldEligibleAccountsCommand;
import br.com.anderson17ads.brazilbank.domain.account.AccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListYieldEligibleAccountsUseCaseAdapterTest {

    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private ListYieldEligibleAccountsUseCaseAdapter useCase;

    @Test
    void shouldReturnThePageOfIdsAfterTheGivenIdWhenListing() {
        // given
        LocalDate yieldDate = LocalDate.of(2026, 12, 17);
        UUID afterId = UUID.randomUUID();
        List<UUID> page = Arrays.asList(UUID.randomUUID(), UUID.randomUUID());
        when(accountRepository.findYieldEligibleIds(yieldDate, afterId, 2)).thenReturn(page);

        // when
        List<UUID> result = useCase.execute(new ListYieldEligibleAccountsCommand(yieldDate, afterId, 2));

        // then
        assertThat(result).isEqualTo(page);
    }
}
