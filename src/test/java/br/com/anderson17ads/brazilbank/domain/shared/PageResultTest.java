package br.com.anderson17ads.brazilbank.domain.shared;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageResultTest {

    @Test
    void shouldRoundTotalPagesUpWhenLastPageIsPartial() {
        PageResult<String> page = new PageResult<>(Arrays.asList("a", "b"), 0, 20, 41);

        assertThat(page.getTotalPages()).isEqualTo(3);
    }

    @Test
    void shouldHaveNoPagesWhenThereAreNoElements() {
        PageResult<String> page = new PageResult<>(Collections.<String>emptyList(), 0, 20, 0);

        assertThat(page.getTotalPages()).isZero();
    }

    @Test
    void shouldKeepPaginationDataWhenMappingContent() {
        // given
        PageResult<Integer> page = new PageResult<>(Arrays.asList(1, 2), 3, 2, 8);

        // when
        PageResult<String> mapped = page.map(number -> "#" + number);

        // then
        assertThat(mapped.getContent()).containsExactly("#1", "#2");
        assertThat(mapped.getPage()).isEqualTo(3);
        assertThat(mapped.getSize()).isEqualTo(2);
        assertThat(mapped.getTotalElements()).isEqualTo(8);
    }

    @Test
    void shouldNotBeChangedFromOutsideWhenSourceListChanges() {
        // given
        List<String> source = new ArrayList<>(Arrays.asList("a"));
        PageResult<String> page = new PageResult<>(source, 0, 20, 1);

        // when
        source.add("b");

        // then
        assertThat(page.getContent()).containsExactly("a");
        assertThatThrownBy(() -> page.getContent().add("c")).isInstanceOf(UnsupportedOperationException.class);
    }
}
