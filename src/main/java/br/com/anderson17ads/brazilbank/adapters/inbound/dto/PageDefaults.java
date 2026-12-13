package br.com.anderson17ads.brazilbank.adapters.inbound.dto;

/**
 * Pagination limits of the API. A maximum page size protects the database
 * from a single request asking for the whole table.
 */
public final class PageDefaults {
    private PageDefaults() {}

    public static final String FIRST_PAGE = "0";
    public static final String DEFAULT_SIZE = "20";
    public static final long MAX_SIZE = 100;
}
