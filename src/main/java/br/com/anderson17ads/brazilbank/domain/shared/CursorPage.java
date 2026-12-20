package br.com.anderson17ads.brazilbank.domain.shared;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * One page of a result read "after item X" (keyset pagination), instead of "skip N items" (offset).
 * There is no total: counting would read every row, which is what this kind of page avoids. It only says whether
 * there is a next page; the next one starts after the last item of this one.
 */
public final class CursorPage<T> {
    private final List<T> content;
    private final boolean hasNext;

    public CursorPage(List<T> content, boolean hasNext) {
        this.content = Collections.unmodifiableList(new ArrayList<>(content));
        this.hasNext = hasNext;
    }

    /**
     * Builds a page from up to size + 1 rows: the extra row is not returned, it only proves there is a next page.
     * Cheaper than counting.
     */
    public static <T> CursorPage<T> fromOneMoreThan(List<T> rows, int size) {
        boolean hasNext = rows.size() > size;
        return new CursorPage<>(hasNext ? rows.subList(0, size) : rows, hasNext);
    }

    public <R> CursorPage<R> map(Function<T, R> mapper) {
        return new CursorPage<>(content.stream().map(mapper).collect(Collectors.toList()), hasNext);
    }

    public List<T> getContent() {
        return content;
    }

    public boolean hasNext() {
        return hasNext;
    }

    /**
     * The item the next page starts after; empty on the last page.
     */
    public Optional<T> getLastIfHasNext() {
        if (!hasNext) {
            return Optional.empty();
        }
        return Optional.of(content.get(content.size() - 1));
    }
}
