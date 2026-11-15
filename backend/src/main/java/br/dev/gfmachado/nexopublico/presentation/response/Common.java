package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.LocalDate;

/** Tipos compartilhados pelas respostas. Ids são os da Câmara (exceto fornecedor e categorias). */
public final class Common {

    private Common() {}

    /**
     * Um percentual com a sua base, para a interface mostrar "87,3% (412 de 472)" e avisar quando a
     * base é pequena.
     *
     * @param percentual Null quando o total é zero.
     */
    public record Indicator(Double percentual, long parte, long total) {}

    public record DeputyRef(int id, String nome, String partido, String uf) {}

    public record LegislativeBodyRef(int id, String sigla, String nome) {}

    /** @param titulo Ex.: "PL 1234/2024". */
    public record LegislativeProposalRef(int id, String titulo, String ementa) {}

    public record VotingEventRef(String id, LocalDate data, String orgao, String descricao, Boolean aprovada,
                             String resultado) {}

    public record ParliamentaryFrontRef(int id, String titulo) {}

    public record Item(String id, String sigla, String nome) {}
}
