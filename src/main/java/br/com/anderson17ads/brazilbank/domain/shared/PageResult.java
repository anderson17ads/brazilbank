package br.com.anderson17ads.brazilbank.domain.shared;

import java.util.List;
import java.util.function.Function;

/**
 * One page of a larger result. Framework-free on purpose: the domain must not depend on Spring's Page.
 */
public final class PageResult<T> {
    private final List<T> content;
    private final int page;
    private final int size;
    private final long totalElements;

    public PageResult(List<T> content, int page, int size, long totalElements) {
        this.content = List.copyOf(content);
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
    }

    public <R> PageResult<R> map(Function<T, R> mapper) {
        List<R> mapped = content.stream().map(mapper).toList();
        return new PageResult<>(mapped, page, size, totalElements);
    }

    public List<T> getContent() {
        return content;
    }

    public int getPage() {
        return page;
    }

    public int getSize() {
        return size;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public int getTotalPages() {
        if (size == 0) {
            return 0;
        }
        return (int) ((totalElements + size - 1) / size);
    }
}
