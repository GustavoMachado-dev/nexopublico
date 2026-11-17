package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Deputy query models. Ids are the Chamber's; amounts in cents; metrics as counts. */
public final class DeputyQueries {

    private DeputyQueries() {}

    public enum SortOrder { NAME, SPENDING, ATTENDANCE, PARTY_LOYALTY, GOVERNMENT_ALIGNMENT, PROPOSALS }

    /**
     * @param inOffice Only those in office in the latest record of the legislative term.
     * @param party     Acronym of the current party.
     */
    public record Filter(int term, String name, String party, String stateCode, String sex, Boolean inOffice,
                         SortOrder order, boolean descending, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** Activity counts in a legislative term (summed over the years of {@code leitura.resumo_deputado}). */
    public record Metrics(long spent, int entries, int votingEventsInOffice, int recordedVotes,
                           int withPartyGuidance, int loyalToParty, int withGovernmentGuidance,
                           int governmentAligned, int meetingsAsMember, int meetingAttendances,
                           int submittedProposals, int enactedProposals) {

        public static final Metrics EMPTY = new Metrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Medians across the deputies of a group (the whole Chamber or a party); percentages with one decimal. */
    public record Medians(Long spent, Double votingAttendance, Double loyalty, Double governmentAlignment,
                           Double meetingAttendance, Double submittedProposals) {}

    /**
     * @param monthlySpending Spending for each month (cents) of the most recent year with data in the legislative
     *                        term; null when there is no spending.
     */
    public record Listing(int id, String name, String party, String stateCode, String situation, Metrics metrics,
                           MonthlySpending monthlySpending) {
        public Listing withMonthlySpending(MonthlySpending g) {
            return new Listing(id, name, party, stateCode, situation, metrics, g);
        }
    }

    /** @param cents 12 values, from January to December. */
    public record MonthlySpending(int year, List<Long> cents) {}

    /**
     * Values of each metric across the deputies of the legislative term, in ascending order: the same basis as the
     * medians ({@link Medians}). Spending in cents; percentages from 0 to 100, with one decimal.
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

    /** Profile with the medians for comparison. */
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
