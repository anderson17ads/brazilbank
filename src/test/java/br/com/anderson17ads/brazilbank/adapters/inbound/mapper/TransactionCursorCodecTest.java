package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.domain.transaction.TransactionCursor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionCursorCodecTest {

    @Test
    void shouldReadBackTheSamePositionWhenTheCursorIsReturnedUnchanged() {
        // given: microseconds, as PostgreSQL stores them; losing them would skip or repeat rows
        TransactionCursor cursor = TransactionCursor.of(LocalDateTime.of(2025, 9, 30, 1, 7, 5, 123456000), UUID.randomUUID());

        // when
        String encoded = TransactionCursorCodec.encode(cursor);

        // then: safe in a URL, without escaping
        assertThat(encoded).matches("[A-Za-z0-9_-]+");
        assertThat(TransactionCursorCodec.decode(encoded)).isEqualTo(cursor);
    }

    @Test
    void shouldKeepAWholeSecondWhenTheTimeHasNoFraction() {
        // given: LocalDateTime prints 01:07 without the seconds when they are zero
        TransactionCursor cursor = TransactionCursor.of(LocalDateTime.of(2025, 9, 30, 1, 7), UUID.randomUUID());

        // when / then
        assertThat(TransactionCursorCodec.decode(TransactionCursorCodec.encode(cursor))).isEqualTo(cursor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"made-up", "!!!", "MjAyNS0wOS0zMFQwMTowNzowNQ"})
    void shouldRefuseACursorThatWasNotMadeByTheApi(String cursor) {
        // when / then
        assertThatThrownBy(() -> TransactionCursorCodec.decode(cursor)).isInstanceOf(InvalidCursorException.class);
    }

    @Test
    void shouldRefuseACursorWithAnInvalidId() {
        // given
        String cursor = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("2025-09-30T01:07:05_not-a-uuid".getBytes(StandardCharsets.UTF_8));

        // when / then
        assertThatThrownBy(() -> TransactionCursorCodec.decode(cursor)).isInstanceOf(InvalidCursorException.class);
    }
}
