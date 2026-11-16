package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;

/** Short references to other entities, used inside the query models. Ids are the Chamber's. */
public final class Refs {

    private Refs() {}

    public record DeputyRef(int id, String name, String party, String stateCode) {}

    public record LegislativeBodyRef(int id, String acronym, String name) {}

    /** @param title E.g. "PL 1234/2024". */
    public record LegislativeProposalRef(int id, String title, String synopsis) {}

    public record VotingEventRef(String id, LocalDate date, String body, String description, Boolean approved) {}

    public record ParliamentaryFrontRef(int id, String title) {}

    /** Generic item of reference lists and of the global search. */
    public record Item(String id, String acronym, String name) {}
}
