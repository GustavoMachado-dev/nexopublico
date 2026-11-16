package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Raw" DTOs for the VOTING EVENTS section of the Chamber's Open Data API.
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
 * The voting event id is alphanumeric (e.g. "2310837-8"). A nonexistent id responds 404 on every endpoint.
 *
 * Official tutorial: https://dadosabertos.camara.leg.br/howtouse/2020-02-07-dados-votacoes.html
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class VotacoesRaw {

    private VotacoesRaw() {}

    /**
     * @api [METHOD :: GET] /votacoes
     *
     * Without dataInicio/dataFim, the API returns only the voting events of the last 30 days.
     * Both dates must be in the same year. Only dataInicio: until the end of that year.
     * Only dataFim: since January 1st of that year. idEvento ignores the date range.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, idOrgao, siglaOrgao, idEvento, idProposicao, data, dataHoraRegistro, idProposicaoObjeto }

        /**
         * All fields are optional query params.
         *
         * @param id           [optional] One or more (alphanumeric) voting event ids.
         * @param idProposicao [optional] One or more proposals voted on or affected by the voting event.
         * @param idEvento     [optional] One or more (deliberative) events in which the voting events took place.
         * @param idOrgao      [optional] One or more Chamber legislative bodies.
         * @param dataInicio   [optional] Start of the range. Must be in the same year as dataFim.
         * @param dataFim      [optional] End of the range. Must be in the same year as dataInicio.
         * @param pagina       [optional] Page number, starting at 1.
         * @param itens        [optional] Maximum number of items per page. API default and maximum: 100.
         * @param ordem        [optional] API default: DESC.
         * @param ordenarPor   [optional] API default: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                List<String> id,
                List<Long>   idProposicao,
                List<Long>   idEvento,
                List<Long>   idOrgao,
                LocalDate    dataInicio,
                LocalDate    dataFim,
                Integer      pagina,
                Integer      itens,
                Ordem        ordem,
                OrdenarPor   ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes"; }
        }

        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<ServerResponseRaw.VotacaoRaw> {
            /**
             * Also used by ProposicoesRaw.Votacoes (same "Votacao" schema in the spec).
             * aprovacao: 1 = approved, 0 = rejected, null when not applicable (e.g. destaque with "Mantido o texto").
             * uriEvento, proposicaoObjeto and uriProposicaoObjeto may be null; without proposicaoObjeto,
             * check BuscarPorId.objetosPossiveis.
             */
            public record VotacaoRaw(
                    String        id,
                    String        uri,
                    LocalDate     data,
                    LocalDateTime dataHoraRegistro,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriEvento,
                    String        proposicaoObjeto,
                    String        uriProposicaoObjeto,
                    String        descricao,
                    Integer       aprovacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /votacoes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Alphanumeric voting event identifier (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}"; }
        }

        public record ServerResponseRaw(
                VotacaoDetalheRaw dados,
                List<LinkRaw>     links
        ) implements ObjetoRaw<ServerResponseRaw.VotacaoDetalheRaw> {
            /**
             * uriEvento/idEvento, descUltimaAberturaVotacao and dataHoraUltimaAberturaVotacao may be null.
             * objetosPossiveis: candidates for the subject of the voting event (may be empty).
             */
            public record VotacaoDetalheRaw(
                    String                          id,
                    String                          uri,
                    LocalDate                       data,
                    LocalDateTime                   dataHoraRegistro,
                    String                          siglaOrgao,
                    String                          uriOrgao,
                    Long                            idOrgao,
                    String                          uriEvento,
                    Long                            idEvento,
                    String                          descricao,
                    Integer                         aprovacao,
                    String                          descUltimaAberturaVotacao,
                    LocalDateTime                   dataHoraUltimaAberturaVotacao,
                    UltimaApresentacaoProposicaoRaw ultimaApresentacaoProposicao,
                    List<EfeitoRegistradoRaw>       efeitosRegistrados,
                    List<ProposicaoRaw>             objetosPossiveis,
                    List<ProposicaoRaw>             proposicoesAfetadas
            ) {}

            /** The object is always present; with no data, all fields are null. */
            public record UltimaApresentacaoProposicaoRaw(
                    LocalDateTime dataHoraRegistro,
                    String        descricao,
                    String        uriProposicaoCitada
            ) {}

            /** Dates come without seconds (e.g. "2023-04-25T13:55"). */
            public record EfeitoRegistradoRaw(
                    String        uriProposicao,
                    String        tituloProposicao,
                    String        descResultado,
                    LocalDateTime dataHoraResultado,
                    String        descUltimaAberturaVotacao,
                    LocalDateTime dataHoraUltimaAberturaVotacao,
                    String        descUltimaApresentacaoProposicao,
                    LocalDateTime dataHoraUltimaApresentacaoProposicao,
                    String        uriProposicaoCitada,
                    String        tituloProposicaoCitada
            ) {}

            /** Same format as ProposicoesRaw.Listar.ProposicaoRaw. ano may be 0, ementa empty (e.g. substitutes). */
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
     * @api [METHOD :: GET] /votacoes/{id}/orientacoes
     *
     * Guidance data exists only for Plenary voting events; for the others, returns an empty list.
     */
    public static final class Orientacoes {

        private Orientacoes() {}

        /** @param id [required] Alphanumeric voting event identifier (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}/orientacoes"; }
        }

        public record ServerResponseRaw(
                List<OrientacaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.OrientacaoRaw> {
            /**
             * codTipoLideranca: "P" = party; "B" = bloc, party federation or leadership
             * (Governo, Maioria, Minoria, Oposição).
             * orientacaoVoto: e.g. "Sim", "Não"; may be "" (empty).
             * codPartidoBloco and uriPartidoBloco are null when codTipoLideranca = "B".
             */
            public record OrientacaoRaw(
                    String orientacaoVoto,
                    String codTipoLideranca,
                    String siglaPartidoBloco,
                    Long   codPartidoBloco,
                    String uriPartidoBloco
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /votacoes/{id}/votos
     *
     * Only open roll-call voting events have votes; symbolic (voice) votes return an empty list (except for records
     * requested by members). Absentees are not listed. Not paginated.
     */
    public static final class Votos {

        private Votos() {}

        /** @param id [required] Alphanumeric voting event identifier (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}/votos"; }
        }

        public record ServerResponseRaw(
                List<VotoRaw> dados,
                List<LinkRaw> links
        ) implements ListaRaw<ServerResponseRaw.VotoRaw> {
            /**
             * tipoVoto: e.g. "Sim", "Não", "Artigo 17" (Speaker of the Chamber, who does not vote).
             * The name deputado_ (with underscore) is the same as in the API's JSON.
             */
            public record VotoRaw(
                    String        tipoVoto,
                    LocalDateTime dataRegistroVoto,
                    DeputadoRaw   deputado_
            ) {}

            /** Same format as DeputadosRaw.Listar.DeputadoRaw. email may be null. */
            public record DeputadoRaw(
                    Long    id,
                    String  uri,
                    String  nome,
                    String  siglaPartido,
                    String  uriPartido,
                    String  siglaUf,
                    Integer idLegislatura,
                    String  urlFoto,
                    String  email
            ) {}
        }
    }
}
