package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.ProposicaoCompleta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw;

import java.util.List;

/**
 * Respostas da API de proposições (*Raw) → ProposicaoCompleta. As URIs viram ids da Câmara.
 * Ao mudar uma regra, incremente VERSAO (gravada em controle.carga).
 */
public final class ProposicaoApiMapper {

    public static final int VERSAO = 1;

    private ProposicaoApiMapper() {}

    public static ProposicaoCompleta toModelo(ProposicoesRaw.BuscarPorId.ServerResponseRaw.ProposicaoDetalheRaw p,
                                             List<ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw> autores,
                                             List<ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw> temas,
                                             List<ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw> tramitacoes) {
        var s = p.statusProposicao();
        return new ProposicaoCompleta(
                p.id().intValue(), p.codTipo(), p.siglaTipo(), p.descricaoTipo(), p.numero(),
                p.ano() == null ? 0 : p.ano(), p.ementa(), vazioParaNull(p.keywords()), p.dataApresentacao(),
                vazioParaNull(p.urlInteiroTeor()), idDaUri(p.uriPropPrincipal()),
                s == null ? null : new ProposicaoCompleta.Status(s.dataHora(), idDaUri(s.uriOrgao()),
                        idDaUri(s.uriUltimoRelator()), s.codSituacao(), s.descricaoSituacao(), s.regime(), s.despacho()),
                autores.stream().map(a -> new ProposicaoCompleta.Autor(a.nome(),
                        a.uri() != null && a.uri().contains("/deputados/") ? idDaUri(a.uri()) : null,
                        a.uri() != null && a.uri().contains("/orgaos/") ? idDaUri(a.uri()) : null,
                        a.codTipo() == null ? null : a.codTipo().intValue(), a.tipo(),
                        a.ordemAssinatura() == null ? 0 : a.ordemAssinatura(),
                        a.proponente() != null && a.proponente() == 1)).toList(),
                temas.stream().filter(t -> t.codTema() != null)
                        .map(t -> new ProposicaoCompleta.Tema(t.codTema(), t.tema(), t.relevancia())).toList(),
                tramitacoes.stream().filter(t -> t.sequencia() != null && t.dataHora() != null)
                        .map(t -> new ProposicaoCompleta.Tramitacao(t.sequencia(), t.dataHora(), idDaUri(t.uriOrgao()),
                                vazioParaNull(t.descricaoTramitacao()), vazioParaNull(t.codTipoTramitacao()),
                                t.codSituacao(), t.descricaoSituacao(), t.regime(), t.despacho())).toList());
    }

    /** ["https://.../orgaos/180"] → 180; vazio ou não numérico → null. */
    static Integer idDaUri(String uri) {
        if (uri == null || uri.isBlank()) return null;
        String fim = uri.replaceAll("/+$", "");
        fim = fim.substring(fim.lastIndexOf('/') + 1);
        return fim.matches("\\d+") ? Integer.valueOf(fim) : null;
    }

    private static String vazioParaNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
