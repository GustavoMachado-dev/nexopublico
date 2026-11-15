package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de deputados. Ids são os da Câmara; valores em centavos; métricas como contagens. */
public final class DeputyQueries {

    private DeputyQueries() {}

    public enum SortOrder { NOME, GASTO, PRESENCA, FIDELIDADE, ALINHAMENTO_GOVERNO, PROPOSICOES }

    /**
     * @param inOffice Só quem está em exercício no último registro da legislatura.
     * @param party     Sigla do partido atual.
     */
    public record Filter(int term, String name, String party, String stateCode, String sex, Boolean inOffice,
                         SortOrder order, boolean descending, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** Contagens de atividade numa legislatura (somadas sobre os anos de leitura.resumo_deputado). */
    public record Metrics(long spent, int entries, int votingEventsInOffice, int recordedVotes,
                           int withPartyGuidance, int loyalToParty, int withGovernmentGuidance,
                           int governmentAligned, int meetingsAsMember, int meetingAttendances,
                           int submittedProposals, int enactedProposals) {

        public static final Metrics EMPTY = new Metrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Medians entre os deputados de um grupo (a Câmara inteira ou um partido); percentuais com uma casa. */
    public record Medians(Long spent, Double votingAttendance, Double loyalty, Double governmentAlignment,
                           Double meetingAttendance, Double submittedProposals) {}

    /** @param monthlySpending Gasto de cada mês (centavos) do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listing(int id, String name, String party, String stateCode, String situation, Metrics metrics,
                           MonthlySpending monthlySpending) {
        public Listing withMonthlySpending(MonthlySpending g) {
            return new Listing(id, name, party, stateCode, situation, metrics, g);
        }
    }

    /** @param cents 12 valores, de janeiro a dezembro. */
    public record MonthlySpending(int year, List<Long> cents) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente: a mesma base das medianas
     * ({@link Medians}). Gasto em centavos; percentuais de 0 a 100, com uma casa.
     */
    public record Distribution(int term, List<Long> spent, List<Double> votingAttendance, List<Double> loyalty,
                               List<Double> governmentAlignment, List<Double> meetingAttendance,
                               List<Double> submittedProposals) {}

    public record Mandate(int term, String party, Integer partyId, String stateCode, String situation,
                          String condition, LocalDate start, LocalDate end) {}

    public record Profile(int id, String name, String civilName, String sex, LocalDate birth,
                         LocalDate death, String birthState, String birthCity, String email,
                         String website, List<String> socialNetworks, Integer initialTerm,
                         Integer finalTerm, Mandate currentMandate, int term, Metrics metrics,
                         int fronts, int currentCommittees, int rapporteurships) {}

    /** Profile com as medianas para comparação. */
    public record ComparedProfile(Profile profile, Medians chamberMedians, Medians partyMedians) {}

    public record Vote(String votingEventId, LocalDate date, String body, String description, Refs.LegislativeProposalRef proposal,
                       String vote, String partyGuidanceVote, String governmentGuidance, Boolean approved) {}

    public record VoteFilter(int deputyId, Integer year, boolean divergencesOnly, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Authorship(int proposalId, String title, String synopsis, LocalDateTime submission,
                          String situation, boolean proponent, int signatureOrder) {}

    public record AuthorshipFilter(int deputyId, String kind, Boolean proponentOnly, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record BodyRole(int bodyId, String acronym, String name, String role, LocalDate start, LocalDate end) {}

    public record FrontMember(int frontId, String title, String role, int term) {}

    public record Activity(List<BodyRole> bodies, List<FrontMember> fronts, int rapporteurships) {}
}
