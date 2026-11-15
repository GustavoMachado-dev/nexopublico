package br.dev.gfmachado.nexopublico.presentation.mapping;

/** Padrões de paginação de toda a API pública: página 1, 20 itens, no máximo 50 (validado nos requests). */
public final class Pagination {

    public static final int PAGINA_PADRAO = 1;
    public static final int ITENS_PADRAO = 20;

    private Pagination() {}

    public static int pagina(Integer pagina) {
        return pagina == null ? PAGINA_PADRAO : pagina;
    }

    public static int itens(Integer itens) {
        return itens == null ? ITENS_PADRAO : itens;
    }
}
