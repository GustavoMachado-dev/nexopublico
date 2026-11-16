package br.dev.gfmachado.nexopublico.presentation.mapping;

/** Pagination defaults for the whole public API: page 1, 20 items, at most 50 (validated in the requests). */
public final class Pagination {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_ITEMS = 20;

    private Pagination() {}

    public static int page(Integer page) {
        return page == null ? DEFAULT_PAGE : page;
    }

    public static int items(Integer items) {
        return items == null ? DEFAULT_ITEMS : items;
    }
}
