package br.com.anderson17ads.brazilbank.adapters.inbound.dto;

/**
 * Pagination limits of the API. A maximum page size protects the database
 * from a single request asking for the whole table.
 */
public final class PageDefaults {
    private PageDefaults() {}

    public static final String FIRST_PAGE = "0";
    public static final String DEFAULT_SIZE = "20";
    public static final long MIN_SIZE = 1;
    public static final long MAX_SIZE = 100;

    public static final String PAGE_MESSAGE = "Page must be zero or greater";
    public static final String MIN_SIZE_MESSAGE = "Size must be at least " + MIN_SIZE;
    public static final String MAX_SIZE_MESSAGE = "Size must be at most " + MAX_SIZE;
}
