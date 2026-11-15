package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Uma proposição com autores, temas e tramitações, como chega pela API (busca sob demanda).
 * Referências a outras entidades por id da Câmara; a gravação as resolve para ids internos.
 */
public record CompleteProposal(
        int chamberId, int codTipo, String kindAcronym, String kindDescription, int number, int year, String synopsis,
        String keywords, LocalDateTime submissionDate, String fullTextUrl, Integer chamberMainId,
        Status status, List<Author> authors, List<Topic> themes, List<ProcessingStep> proceedings) {

    public record Status(LocalDateTime dateTime, Integer chamberBodyId, Integer rapporteurChamberId, Integer codSituacao,
                         String situationDescription, String regime, String dispatch) {}

    public record Author(String name, Integer chamberDeputyId, Integer chamberBodyId, Integer codTipo, String kind,
                        int order, boolean proponent) {}

    public record Topic(int cod, String name, Integer relevance) {}

    public record ProcessingStep(int sequence, LocalDateTime dateTime, Integer chamberBodyId, String proceedingDescription,
                             String codTipoTramitacao, Integer codSituacao, String situationDescription, String regime,
                             String dispatch) {}
}
