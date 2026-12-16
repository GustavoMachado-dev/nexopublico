package br.dev.gfmachado.nexopublico.presentation.mapping;

/** Pagination defaults for the whole public API: page 1, 20 items, at most 50 (validated in the requests). */
public final class Pagination {

    /** Page used when the request omits it. */
    public static final int DEFAULT_PAGE = 1;
    /** Page size used when the request omits it. */
    public static final int DEFAULT_ITEMS = 20;

    /** Static helpers only; the class is not instantiated. */
    private Pagination() {}

    /** Requested page, or DEFAULT_PAGE when the parameter is missing. */
    public static int page(Integer page) {
        return page == null ? DEFAULT_PAGE : page;
    }

    /** Requested page size, or DEFAULT_ITEMS when the parameter is missing. */
    public static int items(Integer items) {
        return items == null ? DEFAULT_ITEMS : items;
    }
}
