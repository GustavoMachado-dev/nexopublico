package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Legislative proposal query models. */
public final class LegislativeProposalQueries {

    private LegislativeProposalQueries() {}

    public enum SortOrder { RELEVANCE, PRESENTATION_DATE, LAST_PROCESSING_STEP }

    /**
     * @param text         Text search in the synopsis and keywords (Portuguese, accent-insensitive).
     * @param kinds         Type acronyms (PL, PEC...).
     * @param author         Id of the authoring deputy.
     * @param authorParty  Party acronym of any authoring deputy on the submission date.
     * @param theme          Chamber code of the topic.
     * @param situation      Chamber code of the situation.
     * @param body         Id of the legislative body where it currently is.
     * @param stalledForDays  No processing step for at least N days.
     */
    public record Filter(String text, List<String> kinds, Integer year, Integer number, Integer author,
                         String authorParty, Integer theme, Integer situation, Integer body, Integer stalledForDays,
                         LocalDate submissionStart, LocalDate submissionEnd, SortOrder order, int page,
                         int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(int id, String title, String kind, String synopsis, LocalDateTime submission,
                           String situation, String currentBody, LocalDateTime lastProceeding, String firstAuthor) {}

    /** @param deputyId Null when the author is not a deputy (legislative body, Senate, Executive...). */
    public record Author(String name, Integer deputyId, String kind, boolean proponent) {}

    public record ProcessingStep(int sequence, LocalDateTime dateTime, String body, String kind, String situation,
                             String dispatch) {}

    public record Detail(int id, String title, String kindAcronym, String kind, int number, int year, String synopsis,
                          String keywords, LocalDateTime submission, String situation, Refs.LegislativeBodyRef currentBody,
                          Refs.DeputyRef rapporteur, String regime, String dispatch, LocalDateTime lastProceeding,
                          String fullTextUrl, Refs.LegislativeProposalRef principal, int attached, List<Author> authors,
                          List<String> themes, List<ProcessingStep> proceedings, List<Refs.VotingEventRef> votingEvents) {}
}
