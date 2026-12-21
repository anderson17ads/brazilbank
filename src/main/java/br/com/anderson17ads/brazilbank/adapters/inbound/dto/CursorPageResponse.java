package br.com.anderson17ads.brazilbank.adapters.inbound.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * A page read by cursor. To get the next page, send next_cursor back as the cursor parameter; it is null on the last
 * page. There is no total and no page number: both would make the database read every row before the page.
 */
public record CursorPageResponse<T>(
        List<T> content,
        int size,

        @JsonProperty("next_cursor")
        @Schema(description = "Send it back as `cursor` to get the next page. Null on the last page. Opaque: do not build "
                + "or change it.", nullable = true)
        String nextCursor
) {
}
