package br.com.anderson17ads.brazilbank.domain.shared;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class CursorPageTest {

    @Test
    void shouldDropTheExtraRowAndHaveANextPageWhenOneMoreThanTheSizeCame() {
        // when
        CursorPage<String> page = CursorPage.fromOneMoreThan(Arrays.asList("a", "b", "c"), 2);

        // then
        assertThat(page.getContent()).containsExactly("a", "b");
        assertThat(page.hasNext()).isTrue();
        assertThat(page.getLastIfHasNext()).contains("b");
    }

    @Test
    void shouldBeTheLastPageWhenExactlyTheSizeCame() {
        // given: a statement whose size is a multiple of the page must not end with an empty page
        CursorPage<String> page = CursorPage.fromOneMoreThan(Arrays.asList("a", "b"), 2);

        // then
        assertThat(page.getContent()).containsExactly("a", "b");
        assertThat(page.hasNext()).isFalse();
        assertThat(page.getLastIfHasNext()).isEmpty();
    }

    @Test
    void shouldBeTheLastPageWhenNothingCame() {
        // when
        CursorPage<String> page = CursorPage.fromOneMoreThan(Collections.<String>emptyList(), 2);

        // then
        assertThat(page.getContent()).isEmpty();
        assertThat(page.getLastIfHasNext()).isEmpty();
    }
}
