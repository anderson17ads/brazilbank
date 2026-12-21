package br.com.anderson17ads.brazilbank.adapters.inbound.batch;

import br.com.anderson17ads.brazilbank.application.command.account.PayDailyYieldCommand;
import br.com.anderson17ads.brazilbank.application.usecase.account.payYield.PayDailyYieldUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.infrastructure.item.Chunk;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SavingsYieldWriterTest {

    @Mock
    private PayDailyYieldUseCase payDailyYieldUseCase;

    @Test
    void shouldPayTheYieldOfTheDayToEachAccountOfTheChunk() {
        // given
        LocalDate yieldDate = LocalDate.of(2026, 12, 17);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        // when
        new SavingsYieldWriter(payDailyYieldUseCase, yieldDate).write(new Chunk<>(Arrays.asList(first, second)));

        // then
        ArgumentCaptor<PayDailyYieldCommand> commands = ArgumentCaptor.forClass(PayDailyYieldCommand.class);
        verify(payDailyYieldUseCase, times(2)).execute(commands.capture());
        assertThat(commands.getAllValues())
                .extracting(PayDailyYieldCommand::getAccountId, PayDailyYieldCommand::getYieldDate)
                .containsExactly(tuple(first, yieldDate), tuple(second, yieldDate));
    }
}
