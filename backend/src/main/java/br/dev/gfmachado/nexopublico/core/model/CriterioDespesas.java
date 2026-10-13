package br.dev.gfmachado.nexopublico.core.model;

/**
 * Filtro de lançamentos de um deputado.
 *
 * @param deputadoId    Id interno do deputado.
 * @param mes           Opcional.
 * @param tipoDespesaId Opcional.
 * @param pagina        A partir de 1.
 */
public record CriterioDespesas(int deputadoId, int ano, Integer mes, Integer tipoDespesaId, int pagina, int tamanho) {

    public long deslocamento() {
        return (long) (pagina - 1) * tamanho;
    }
}
