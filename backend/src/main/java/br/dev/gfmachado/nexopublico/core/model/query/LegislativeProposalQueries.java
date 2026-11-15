package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de proposições. */
public final class LegislativeProposalQueries {

    private LegislativeProposalQueries() {}

    public enum SortOrder { RELEVANCIA, APRESENTACAO, ULTIMA_TRAMITACAO }

    /**
     * @param text         Search textual na ementa e nas palavras-chave (português, sem acento).
     * @param kinds         Siglas de tipo (PL, PEC...).
     * @param author         Id do deputado autor.
     * @param authorParty  Sigla do partido de algum deputado autor na data da apresentação.
     * @param theme          Código do tema na Câmara.
     * @param situation      Código da situação na Câmara.
     * @param body         Id do órgão onde está agora.
     * @param stalledForDays  Sem tramitação há pelo menos N dias.
     */
    public record Filter(String text, List<String> kinds, Integer year, Integer number, Integer author,
                         String authorParty, Integer theme, Integer situation, Integer body, Integer stalledForDays,
                         LocalDate submissionStart, LocalDate submissionEnd, SortOrder order, int page,
                         int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    public record Listing(int id, String title, String kind, String synopsis, LocalDateTime submission,
                           String situation, String currentBody, LocalDateTime lastProceeding, String firstAuthor) {}

    /** @param deputyId Null quando o autor não é deputado (órgão, Senado, Executivo...). */
    public record Author(String name, Integer deputyId, String kind, boolean proponent) {}

    public record ProcessingStep(int sequence, LocalDateTime dateTime, String body, String kind, String situation,
                             String dispatch) {}

    public record Detail(int id, String title, String kindAcronym, String kind, int number, int year, String synopsis,
                          String keywords, LocalDateTime submission, String situation, Refs.LegislativeBodyRef currentBody,
                          Refs.DeputyRef rapporteur, String regime, String dispatch, LocalDateTime lastProceeding,
                          String fullTextUrl, Refs.LegislativeProposalRef principal, int attached, List<Author> authors,
                          List<String> themes, List<ProcessingStep> proceedings, List<Refs.VotingEventRef> votingEvents) {}
}
