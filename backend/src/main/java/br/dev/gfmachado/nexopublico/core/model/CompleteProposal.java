package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A legislative proposal with authors, topics and processing steps, as it arrives from the API (on-demand fetch).
 * References to other entities use Chamber ids; persistence resolves them to internal ids.
 */
public record CompleteProposal(
        int chamberId, int kindCode, String kindAcronym, String kindDescription, int number, int year, String synopsis,
        String keywords, LocalDateTime submissionDate, String fullTextUrl, Integer chamberMainId,
        Status status, List<Author> authors, List<Topic> themes, List<ProcessingStep> proceedings) {

    public record Status(LocalDateTime dateTime, Integer chamberBodyId, Integer rapporteurChamberId, Integer situationCode,
                         String situationDescription, String regime, String dispatch) {}

    public record Author(String name, Integer chamberDeputyId, Integer chamberBodyId, Integer kindCode, String kind,
                        int order, boolean proponent) {}

    public record Topic(int code, String name, Integer relevance) {}

    public record ProcessingStep(int sequence, LocalDateTime dateTime, Integer chamberBodyId, String proceedingDescription,
                             String proceedingKindCode, Integer situationCode, String situationDescription, String regime,
                             String dispatch) {}
}
