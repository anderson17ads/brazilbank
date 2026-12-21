package br.com.anderson17ads.brazilbank.adapters.inbound.mapper;

import br.com.anderson17ads.brazilbank.adapters.inbound.dto.CursorPageResponse;
import br.com.anderson17ads.brazilbank.adapters.inbound.dto.PageResponse;
import br.com.anderson17ads.brazilbank.domain.shared.CursorPage;
import br.com.anderson17ads.brazilbank.domain.shared.PageCursor;
import br.com.anderson17ads.brazilbank.domain.shared.PageResult;

import java.util.function.Function;

public class InboundPageMapper {
    public static <T, R> PageResponse<R> toResponse(PageResult<T> page, Function<T, R> itemMapper) {
        return new PageResponse<>(
                page.map(itemMapper).getContent(),
                page.getPage(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    /**
     * @param cursor the next_cursor of the previous page; null or empty for the first page, which returns null
     */
    public static PageCursor toCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        return PageCursorCodec.decode(cursor);
    }

    /**
     * @param positionOf where an item is in the list (its creation time and id): the next page starts after the last
     */
    public static <T, R> CursorPageResponse<R> toResponse(
            CursorPage<T> page,
            int size,
            Function<T, R> itemMapper,
            Function<T, PageCursor> positionOf
    ) {
        return new CursorPageResponse<>(
                page.map(itemMapper).getContent(),
                size,
                page.getLastIfHasNext()
                        .map(last -> PageCursorCodec.encode(positionOf.apply(last)))
                        .orElse(null)
        );
    }
}
