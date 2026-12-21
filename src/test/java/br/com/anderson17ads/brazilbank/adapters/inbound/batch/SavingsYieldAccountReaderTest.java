package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import br.com.anderson17ads.brazilbank.application.command.account.ListYieldEligibleAccountsCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.listYieldEligible.ListYieldEligibleAccountsUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.infrastructure.item.ExecutionContext;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavingsYieldAccountReaderTest {

    private static final LocalDate YIELD_DATE = LocalDate.of(2026, 12, 17);
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();
    private static final UUID THIRD = UUID.randomUUID();

    @Mock
    private ListYieldEligibleAccountsUseCase useCase;

    @Test
    void shouldReadPageAfterPageContinuingAfterTheLastIdUntilAShortPage() {
        // given pages of 2: a full page, then a short one (the last)
        when(useCase.execute(any(ListYieldEligibleAccountsCommand.class)))
                .thenReturn(Arrays.asList(FIRST, SECOND))
                .thenReturn(Collections.singletonList(THIRD));
        SavingsYieldAccountReader reader = openedReader(new ExecutionContext());

        // when
        List<UUID> read = Arrays.asList(reader.read(), reader.read(), reader.read(), reader.read());

        // then
        assertThat(read).containsExactly(FIRST, SECOND, THIRD, null);
        ArgumentCaptor<ListYieldEligibleAccountsCommand> pages =
                ArgumentCaptor.forClass(ListYieldEligibleAccountsCommand.class);
        verify(useCase, times(2)).execute(pages.capture());
        assertThat(pages.getAllValues().get(0).getAfterId()).isNull();
        assertThat(pages.getAllValues().get(1).getAfterId()).isEqualTo(SECOND);
        assertThat(pages.getAllValues().get(1).getYieldDate()).isEqualTo(YIELD_DATE);
    }

    @Test
    void shouldSaveTheLastIdHandedOutWhenUpdatingTheContext() {
        // given
        when(useCase.execute(any(ListYieldEligibleAccountsCommand.class))).thenReturn(Arrays.asList(FIRST, SECOND));
        ExecutionContext context = new ExecutionContext();
        SavingsYieldAccountReader reader = openedReader(context);
        reader.read();

        // when
        reader.update(context);

        // then
        assertThat(context.getString(SavingsYieldAccountReader.LAST_READ_ID)).isEqualTo(FIRST.toString());
    }

    @Test
    void shouldContinueAfterTheSavedIdWhenRestarted() {
        // given a context saved by a run that failed after handing out SECOND
        ExecutionContext context = new ExecutionContext();
        context.putString(SavingsYieldAccountReader.LAST_READ_ID, SECOND.toString());
        when(useCase.execute(any(ListYieldEligibleAccountsCommand.class))).thenReturn(Collections.singletonList(THIRD));
        SavingsYieldAccountReader reader = openedReader(context);

        // when
        UUID read = reader.read();

        // then
        assertThat(read).isEqualTo(THIRD);
        ArgumentCaptor<ListYieldEligibleAccountsCommand> page =
                ArgumentCaptor.forClass(ListYieldEligibleAccountsCommand.class);
        verify(useCase).execute(page.capture());
        assertThat(page.getValue().getAfterId()).isEqualTo(SECOND);
    }

    @Test
    void shouldReturnNullAndAskOnlyOnceWhenThereAreNoAccounts() {
        // given
        when(useCase.execute(any(ListYieldEligibleAccountsCommand.class))).thenReturn(Collections.<UUID>emptyList());
        SavingsYieldAccountReader reader = openedReader(new ExecutionContext());

        // when / then
        assertThat(reader.read()).isNull();
        assertThat(reader.read()).isNull();
        verify(useCase, times(1)).execute(any(ListYieldEligibleAccountsCommand.class));
    }

    private SavingsYieldAccountReader openedReader(ExecutionContext context) {
        SavingsYieldAccountReader reader = new SavingsYieldAccountReader(useCase, YIELD_DATE, 2);
        reader.open(context);
        return reader;
    }
}
