package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de frentes parlamentares. */
public final class ParliamentaryFrontQueries {

    private ParliamentaryFrontQueries() {}

    public record Filter(int term, String search, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(int id, String title, int term, String coordinator, int members) {}

    public record Member(int deputyId, String name, String party, String stateCode, String title) {}

    public record PartyCount(String acronym, int members) {}

    public record Detail(int id, String title, int term, LocalDate creation, String phone, String situation,
                          String documentUrl, Refs.DeputyRef coordinator, List<Member> members,
                          List<PartyCount> byParty) {}
}
