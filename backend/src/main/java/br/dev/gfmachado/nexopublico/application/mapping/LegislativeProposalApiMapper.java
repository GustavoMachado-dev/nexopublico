package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw;

import java.util.List;

/**
 * Legislative proposal API responses (*Raw) → CompleteProposal.
 * The URIs become Chamber ids.
 *
 * When changing a rule, increment VERSION
 * (stored in {@code controle.carga}).
 */
public final class LegislativeProposalApiMapper {

    public static final int VERSION = 1;

    private LegislativeProposalApiMapper() {}

    public static CompleteProposal toModel(ProposicoesRaw.BuscarPorId.ServerResponseRaw.ProposicaoDetalheRaw p,
                                             List<ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw> authors,
                                             List<ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw> themes,
                                             List<ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw> proceedings) {
        var s = p.statusProposicao();
        return new CompleteProposal(
                p.id().intValue(), p.codTipo(), p.siglaTipo(), p.descricaoTipo(), p.numero(),
                p.ano() == null ? 0 : p.ano(), p.ementa(), emptyToNull(p.keywords()), p.dataApresentacao(),
                emptyToNull(p.urlInteiroTeor()), idFromUri(p.uriPropPrincipal()),
                s == null ? null : new CompleteProposal.Status(s.dataHora(), idFromUri(s.uriOrgao()),
                        idFromUri(s.uriUltimoRelator()), s.codSituacao(), s.descricaoSituacao(), s.regime(), s.despacho()),
                authors.stream().map(a -> new CompleteProposal.Author(a.nome(),
                        a.uri() != null && a.uri().contains("/deputados/") ? idFromUri(a.uri()) : null,
                        a.uri() != null && a.uri().contains("/orgaos/") ? idFromUri(a.uri()) : null,
                        a.codTipo() == null ? null : a.codTipo().intValue(), a.tipo(),
                        a.ordemAssinatura() == null ? 0 : a.ordemAssinatura(),
                        a.proponente() != null && a.proponente() == 1)).toList(),
                themes.stream().filter(t -> t.codTema() != null)
                        .map(t -> new CompleteProposal.Topic(t.codTema(), t.tema(), t.relevancia())).toList(),
                proceedings.stream().filter(t -> t.sequencia() != null && t.dataHora() != null)
                        .map(t -> new CompleteProposal.ProcessingStep(t.sequencia(), t.dataHora(), idFromUri(t.uriOrgao()),
                                emptyToNull(t.descricaoTramitacao()), emptyToNull(t.codTipoTramitacao()),
                                t.codSituacao(), t.descricaoSituacao(), t.regime(), t.despacho())).toList());
    }

    /**
     * "https://.../orgaos/180" → 180.
     * Empty or non-numeric → null.
     */
    static Integer idFromUri(String uri) {
        if (uri == null || uri.isBlank()) return null;
        String end = uri.replaceAll("/+$", "");
        end = end.substring(end.lastIndexOf('/') + 1);
        return end.matches("\\d+") ? Integer.valueOf(end) : null;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
