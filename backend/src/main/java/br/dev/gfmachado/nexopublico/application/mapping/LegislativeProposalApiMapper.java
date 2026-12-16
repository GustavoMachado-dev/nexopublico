package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw;

import java.util.List;

/** Maps Chamber legislative proposal API responses to CompleteProposal. */
public final class LegislativeProposalApiMapper {

    /**
     * Records the mapping version stored in controle.carga.
     * Increment this version whenever a mapping rule changes.
     */
    public static final int VERSION = 1;

    /** Prevents instantiation of the mapper. */
    private LegislativeProposalApiMapper() {}

    /**
     * Combines proposal details and available status with authors, topics and proceedings.
     * A topic requires a code. A processing step requires a sequence and a timestamp.
     */
    public static CompleteProposal toModel(
        ProposicoesRaw.BuscarPorId.ServerResponseRaw.ProposicaoDetalheRaw p,
        List<ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw> authors,
        List<ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw> themes,
        List<ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw> proceedings
    ) {
        var s = p.statusProposicao();

        return new CompleteProposal(
            p.id().intValue(),
            p.codTipo(),
            p.siglaTipo(),
            p.descricaoTipo(),
            p.numero(),
            p.ano() == null ? 0 : p.ano(),
            p.ementa(),
            emptyToNull(p.keywords()),
            p.dataApresentacao(),
            emptyToNull(p.urlInteiroTeor()),
            idFromUri(p.uriPropPrincipal()),
            s == null
                ? null
                : new CompleteProposal.Status(
                    s.dataHora(),
                    idFromUri(s.uriOrgao()),
                    idFromUri(s.uriUltimoRelator()),
                    s.codSituacao(),
                    s.descricaoSituacao(),
                    s.regime(),
                    s.despacho()
                ),
            authors.stream()
                .map(LegislativeProposalApiMapper::toAuthor)
                .toList(),
            themes.stream()
                .filter(t -> t.codTema() != null)
                .map(LegislativeProposalApiMapper::toTopic)
                .toList(),
            proceedings.stream()
                .filter(t -> t.sequencia() != null && t.dataHora() != null)
                .map(LegislativeProposalApiMapper::toProcessingStep)
                .toList()
        );
    }

    /**
     * Derives deputy and legislative body IDs from the matching URI paths.
     * The API flag value 1 identifies a proponent.
     */
    private static CompleteProposal.Author toAuthor(
        ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw a
    ) {
        return new CompleteProposal.Author(
            a.nome(),
            a.uri() != null && a.uri().contains("/deputados/")
                ? idFromUri(a.uri())
                : null,
            a.uri() != null && a.uri().contains("/orgaos/")
                ? idFromUri(a.uri())
                : null,
            a.codTipo() == null ? null : a.codTipo().intValue(),
            a.tipo(),
            a.ordemAssinatura() == null ? 0 : a.ordemAssinatura(),
            a.proponente() != null && a.proponente() == 1
        );
    }

    /** Maps the topic code, name and relevance supplied by the API. */
    private static CompleteProposal.Topic toTopic(
        ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw t
    ) {
        return new CompleteProposal.Topic(
            t.codTema(),
            t.tema(),
            t.relevancia()
        );
    }

    /** Maps a proceeding and derives the legislative body ID from its URI. */
    private static CompleteProposal.ProcessingStep toProcessingStep(
        ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw t
    ) {
        return new CompleteProposal.ProcessingStep(
            t.sequencia(),
            t.dataHora(),
            idFromUri(t.uriOrgao()),
            emptyToNull(t.descricaoTramitacao()),
            emptyToNull(t.codTipoTramitacao()),
            t.codSituacao(),
            t.descricaoSituacao(),
            t.regime(),
            t.despacho()
        );
    }

    /**
     * Reads the numeric final URI segment after removing trailing slashes.
     * Missing or nonnumeric segments yield null. A number outside the int
     * range raises NumberFormatException.
     */
    static Integer idFromUri(String uri) {
        if (uri == null || uri.isBlank()) {
            return null;
        }

        String end = uri.replaceAll("/+$", "");
        end = end.substring(end.lastIndexOf('/') + 1);
        return end.matches("\\d+") ? Integer.valueOf(end) : null;
    }

    /** Maps missing or blank text to null and preserves other text as supplied. */
    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
