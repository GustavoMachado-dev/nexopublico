package br.dev.gfmachado.nexopublico.core.model;

import java.util.Locale;

/**
 * Resultado de uma votação. A Câmara informa aprovada/rejeitada na maioria das votações; nos destaques e em parte
 * das votações de texto, o campo vem vazio e o resultado está só na descrição ("Mantido o texto", "Suprimido o
 * texto", "Aprovado o requerimento"). Sem nenhum dos dois, o resultado é desconhecido (null).
 *
 * <p>A mesma regra existe em SQL, para filtrar: {@code ConsultaVotacoesAdapter.RESULTADO}.
 */
public enum ResultadoVotacao {
    APROVADA, REJEITADA, TEXTO_MANTIDO, TEXTO_SUPRIMIDO;

    public static ResultadoVotacao de(Boolean aprovada, String descricao) {
        if (aprovada != null) return aprovada ? APROVADA : REJEITADA;
        if (descricao == null) return null;
        String d = descricao.strip().toLowerCase(Locale.ROOT);
        if (d.startsWith("aprovad")) return APROVADA;
        if (d.startsWith("rejeitad")) return REJEITADA;
        if (d.startsWith("mantid")) return TEXTO_MANTIDO;
        if (d.startsWith("suprimid")) return TEXTO_SUPRIMIDO;
        return null;
    }

    /** Valor do parâmetro de filtro ("aprovada", "texto-mantido"...), ou null. */
    public static ResultadoVotacao doParametro(String valor) {
        return valor == null ? null : valueOf(valor.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
