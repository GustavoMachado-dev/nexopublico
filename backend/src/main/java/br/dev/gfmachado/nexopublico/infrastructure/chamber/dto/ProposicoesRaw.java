package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Raw" DTOs for the LEGISLATIVE PROPOSALS section of the Chamber's Open Data API.
 * Each endpoint has its own nested class containing:
 *   - ClientRequestRaw  -> parameters sent to the Chamber (field names match the API's)
 *   - ServerResponseRaw -> exact mirror of the JSON returned by the Chamber
 *
 * The URI of any ClientRequestRaw is built by ChamberQueryBuilder.
 *
 * Required vs. optional (per the spec):
 *   - [required] path params ({id}); null throws IllegalArgumentException in ChamberQueryBuilder.
 *   - [optional] all query params; null (or an empty list) is omitted from the URI and the API applies its default.
 *
 * Besides /proposicoes/**, includes the /referencias endpoints the spec groups under the Proposições section.
 *
 * Note: in the spec, the response schemas of /proposicoes/{id}, /proposicoes/{id}/tramitacoes and of
 * several /referencias are wrong (generic or from other sections). The records below were
 * built from real API responses.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class ProposicoesRaw {

    private ProposicoesRaw() {}

    /**
     * @api [METHOD :: GET] /proposicoes
     *
     * Without filters, the API returns only the legislative proposals presented or processed in the last 30 days.
     * If id, ano, dataApresentacaoInicio, dataApresentacaoFim or autor are given, the processing date range
     * is applied only when dataInicio and/or dataFim are passed explicitly.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, codTipo, siglaTipo, numero, ano }

        /**
         * All fields are optional query params.
         *
         * @param id                     [optional] One or more legislative proposal ids.
         * @param siglaTipo              [optional] One or more type acronyms (e.g. PL, PEC). See SiglaTipo.
         * @param numero                 [optional] One or more official numbers (e.g. the 1234 in "PL 1234/2016").
         * @param ano                    [optional] One or more presentation years (YYYY).
         * @param codTipo                [optional] One or more type codes. See SiglaTipo (cod field).
         * @param idDeputadoAutor        [optional] One or more author deputy ids.
         * @param autor                  [optional] Author's name or part of it; the API requires the value in quotes.
         * @param siglaPartidoAutor      [optional] One or more party acronyms of the authors.
         * @param idPartidoAutor         [optional] Party id of the authors.
         * @param siglaUfAutor           [optional] One or more state (UF) acronyms for which the authors were elected.
         * @param keywords               [optional] One or more topic keywords.
         * @param tramitacaoSenado       [optional] true to return only proposals already processed in the Senate.
         * @param dataInicio             [optional] Start of the processing date range. API default: 30 days ago.
         * @param dataFim                [optional] End of the processing date range. API default: today.
         * @param dataApresentacaoInicio [optional] Start of the presentation date range.
         * @param dataApresentacaoFim    [optional] End of the presentation date range.
         * @param codSituacao            [optional] One or more status codes. See CodSituacao.
         * @param codTema                [optional] One or more topic codes. See CodTema.
         * @param pagina                 [optional] Page number, starting at 1.
         * @param itens                  [optional] Maximum number of items per page.
         * @param ordem                  [optional] API default: ASC.
         * @param ordenarPor             [optional] API default: id.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<String>  siglaTipo,
                List<Integer> numero,
                List<Integer> ano,
                List<Integer> codTipo,
                List<Long>    idDeputadoAutor,
                String        autor,
                List<String>  siglaPartidoAutor,
                Long          idPartidoAutor,
                List<String>  siglaUfAutor,
                List<String>  keywords,
                Boolean       tramitacaoSenado,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                LocalDate     dataApresentacaoInicio,
                LocalDate     dataApresentacaoFim,
                List<Integer> codSituacao,
                List<Integer> codTema,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes"; }
        }

        public record ServerResponseRaw(
                List<ProposicaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.ProposicaoRaw> {
            /** dataApresentacao comes without seconds (e.g. "2020-07-03T16:28"). */
            public record ProposicaoRaw(
                    Long          id,
                    String        uri,
                    String        siglaTipo,
                    Integer       codTipo,
                    Integer       numero,
                    Integer       ano,
                    String        ementa,
                    LocalDateTime dataApresentacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Legislative proposal identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}"; }
        }

        public record ServerResponseRaw(
                ProposicaoDetalheRaw dados,
                List<LinkRaw>        links
        ) implements ObjetoRaw<ServerResponseRaw.ProposicaoDetalheRaw> {
            /** Usually null: uriPropPrincipal, uriPropAnterior, uriPropPosterior, urnFinal, texto, justificativa. */
            public record ProposicaoDetalheRaw(
                    Long                id,
                    String              uri,
                    String              siglaTipo,
                    Integer             codTipo,
                    Integer             numero,
                    Integer             ano,
                    String              ementa,
                    LocalDateTime       dataApresentacao,
                    String              uriOrgaoNumerador,
                    StatusProposicaoRaw statusProposicao,
                    String              uriAutores,
                    String              descricaoTipo,
                    String              ementaDetalhada,
                    String              keywords,
                    String              uriPropPrincipal,
                    String              uriPropAnterior,
                    String              uriPropPosterior,
                    String              urlInteiroTeor,
                    String              urnFinal,
                    String              texto,
                    String              justificativa
            ) {}

            /** Latest processing step; same format as Tramitacoes.TramitacaoRaw. codTipoTramitacao comes as String. */
            public record StatusProposicaoRaw(
                    LocalDateTime dataHora,
                    Integer       sequencia,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriUltimoRelator,
                    String        regime,
                    String        descricaoTramitacao,
                    String        codTipoTramitacao,
                    String        descricaoSituacao,
                    Integer       codSituacao,
                    String        despacho,
                    String        url,
                    String        ambito,
                    String        apreciacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/autores
     */
    public static final class Autores {

        private Autores() {}

        /** @param id [required] Legislative proposal identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/autores"; }
        }

        public record ServerResponseRaw(
                List<AutorRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.AutorRaw> {
            /**
             * uri points to /deputados/{id} or /orgaos/{id}, depending on the author type.
             * codTipo follows CodTipoAutor.
             */
            public record AutorRaw(
                    String  uri,
                    String  nome,
                    Long    codTipo,
                    String  tipo,
                    Integer ordemAssinatura,
                    Integer proponente
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/relacionadas
     */
    public static final class Relacionadas {

        private Relacionadas() {}

        /** @param id [required] Legislative proposal identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/relacionadas"; }
        }

        public record ServerResponseRaw(
                List<ProposicaoRelacionadaRaw> dados,
                List<LinkRaw>                  links
        ) implements ListaRaw<ServerResponseRaw.ProposicaoRelacionadaRaw> {
            /** Unlike Listar: here codTipo, numero and ano come as String (ano may be "0"). */
            public record ProposicaoRelacionadaRaw(
                    Long          id,
                    String        uri,
                    String        siglaTipo,
                    String        codTipo,
                    String        numero,
                    String        ano,
                    String        ementa,
                    LocalDateTime dataApresentacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/temas
     */
    public static final class Temas {

        private Temas() {}

        /** @param id [required] Legislative proposal identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/temas"; }
        }

        public record ServerResponseRaw(
                List<TemaRaw> dados,
                List<LinkRaw> links
        ) implements ListaRaw<ServerResponseRaw.TemaRaw> {
            /** codTema follows CodTema. */
            public record TemaRaw(
                    Integer codTema,
                    String  tema,
                    Integer relevancia
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/tramitacoes
     */
    public static final class Tramitacoes {

        private Tramitacoes() {}

        /**
         * @param id         [required] Legislative proposal identifier (path param).
         * @param dataInicio [optional] Start of the processing date range.
         * @param dataFim    [optional] End of the processing date range.
         */
        public record ClientRequestRaw(
                Long      id,
                LocalDate dataInicio,
                LocalDate dataFim
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/tramitacoes"; }
        }

        /** Not paginated: returns the whole history at once. */
        public record ServerResponseRaw(
                List<TramitacaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.TramitacaoRaw> {
            /** uriUltimoRelator and url may be null. codTipoTramitacao comes as String (see CodTipoTramitacao). */
            public record TramitacaoRaw(
                    LocalDateTime dataHora,
                    Integer       sequencia,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriUltimoRelator,
                    String        regime,
                    String        descricaoTramitacao,
                    String        codTipoTramitacao,
                    String        descricaoSituacao,
                    Integer       codSituacao,
                    String        despacho,
                    String        url,
                    String        ambito,
                    String        apreciacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/votacoes
     *
     * Note: for a proposal with no voting events the API responds 404 (code 6), not an empty list.
     */
    public static final class Votacoes {

        private Votacoes() {}

        public enum OrdenarPor { id, dataHoraRegistro }

        /**
         * @param id         [required] Legislative proposal identifier (path param).
         * @param ordem      [optional] API default: DESC.
         * @param ordenarPor [optional] API default: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                Long       id,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/votacoes"; }
        }

        /** Items reuse VotacaoRaw from VotacoesRaw (same "Votacao" schema in the spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codSituacao
     */
    public static final class CodSituacao {

        private CodSituacao() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codSituacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesProposicao
     */
    public static final class SituacoesProposicao {

        private SituacoesProposicao() {}

        /** Endpoint without parameters. Returns the same content as /referencias/proposicoes/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesProposicao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTema
     */
    public static final class CodTema {

        private CodTema() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTema"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTipoAutor
     */
    public static final class CodTipoAutor {

        private CodTipoAutor() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTipoAutor"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposAutor
     */
    public static final class TiposAutor {

        private TiposAutor() {}

        /** Endpoint without parameters. Returns the same content as /referencias/proposicoes/codTipoAutor. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposAutor"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTipoTramitacao
     */
    public static final class CodTipoTramitacao {

        private CodTipoTramitacao() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTipoTramitacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposTramitacao
     */
    public static final class TiposTramitacao {

        private TiposTramitacao() {}

        /** Endpoint without parameters. Returns the same content as /referencias/proposicoes/codTipoTramitacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposTramitacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/siglaTipo
     */
    public static final class SiglaTipo {

        private SiglaTipo() {}

        /** Endpoint without parameters. Here sigla is filled in (e.g. "PL") and cod is the codTipo. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/siglaTipo"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposProposicao
     */
    public static final class TiposProposicao {

        private TiposProposicao() {}

        /** Endpoint without parameters. Returns the same content as /referencias/proposicoes/siglaTipo. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposProposicao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
