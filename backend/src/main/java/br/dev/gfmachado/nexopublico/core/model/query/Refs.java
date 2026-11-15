package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;

/** Referências curtas a outras entidades, usadas dentro dos modelos de consulta. Ids são os da Câmara. */
public final class Refs {

    private Refs() {}

    public record DeputyRef(int id, String name, String party, String stateCode) {}

    public record LegislativeBodyRef(int id, String acronym, String name) {}

    /** @param title Ex.: "PL 1234/2024". */
    public record LegislativeProposalRef(int id, String title, String synopsis) {}

    public record VotingEventRef(String id, LocalDate date, String body, String description, Boolean approved) {}

    public record ParliamentaryFrontRef(int id, String title) {}

    /** Item genérico de listas de referência e da busca global. */
    public record Item(String id, String acronym, String name) {}
}
