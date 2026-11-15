package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/** Tipos compartilhados pelas respostas. Ids são os da Câmara (exceto fornecedor e categorias). */
public final class Common {

    private Common() {}

    /**
     * Um percentual com a sua base, para a interface mostrar "87,3% (412 de 472)" e avisar quando a
     * base é pequena.
     *
     * @param percentage Null quando o total é zero.
     */
    public record Indicator(@JsonProperty("percentual") Double percentage, @JsonProperty("parte") long part, long total) {}

    public record DeputyRef(int id, @JsonProperty("nome") String name, @JsonProperty("partido") String party, @JsonProperty("uf") String stateCode) {}

    public record LegislativeBodyRef(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name) {}

    /** @param title Ex.: "PL 1234/2024". */
    public record LegislativeProposalRef(int id, @JsonProperty("titulo") String title, @JsonProperty("ementa") String synopsis) {}

    public record VotingEventRef(String id, @JsonProperty("data") LocalDate date, @JsonProperty("orgao") String body, @JsonProperty("descricao") String description, @JsonProperty("aprovada") Boolean approved,
                             @JsonProperty("resultado") String result) {}

    public record ParliamentaryFrontRef(int id, @JsonProperty("titulo") String title) {}

    public record Item(String id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name) {}
}
