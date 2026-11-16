package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.EventoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Raw" DTOs for the LEGISLATIVE BODIES section of the Chamber's Open Data API.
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
 * Besides /orgaos/**, includes the /referencias endpoints the spec groups under the Órgãos section.
 * Legislative body types (/referencias/orgaos/codTipoOrgao and /referencias/tiposOrgao) live in ReferenciasRaw.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class OrgaosRaw {

    private OrgaosRaw() {}

    /**
     * @api [METHOD :: GET] /orgaos
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, sigla, nome, apelido, codTipoOrgao, tipoOrgao, dataInicio, dataFim }

        /**
         * All fields are optional query params.
         *
         * @param id           [optional] One or more legislative body ids.
         * @param sigla        [optional] One or more acronyms (e.g. CCJC, PLEN).
         * @param codTipoOrgao [optional] One or more type codes. See ReferenciasRaw.CodTipoOrgao.
         * @param dataInicio   [optional] Start of the range in which the legislative body was active.
         * @param dataFim      [optional] End of the range in which the legislative body was active.
         * @param pagina       [optional] Page number, starting at 1.
         * @param itens        [optional] Maximum number of items per page. API default: 100.
         * @param ordem        [optional] API default: ASC.
         * @param ordenarPor   [optional] API default: id.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<String>  sigla,
                List<Integer> codTipoOrgao,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos"; }
        }

        public record ServerResponseRaw(
                List<OrgaoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.OrgaoRaw> {
            /** Same format as EventosRaw.Listar.OrgaoRaw. nomeResumido may be null. */
            public record OrgaoRaw(
                    Long    id,
                    String  uri,
                    String  sigla,
                    String  nome,
                    String  apelido,
                    Long    codTipoOrgao,
                    String  tipoOrgao,
                    String  nomePublicacao,
                    String  nomeResumido
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Legislative body identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}"; }
        }

        public record ServerResponseRaw(
                OrgaoDetalheRaw dados,
                List<LinkRaw>   links
        ) implements ObjetoRaw<ServerResponseRaw.OrgaoDetalheRaw> {
            /**
             * Dates come without seconds (e.g. "2020-03-20T00:00") and may be null;
             * a null dataFim means the legislative body is active.
             * casa was "" in every observed response. sala and urlWebsite may be null.
             */
            public record OrgaoDetalheRaw(
                    Long          id,
                    String        uri,
                    String        sigla,
                    String        nome,
                    String        apelido,
                    Long          codTipoOrgao,
                    String        tipoOrgao,
                    String        nomePublicacao,
                    String        nomeResumido,
                    LocalDateTime dataInicio,
                    LocalDateTime dataInstalacao,
                    LocalDateTime dataFim,
                    LocalDateTime dataFimOriginal,
                    String        casa,
                    String        sala,
                    String        urlWebsite
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/eventos
     *
     * Without dates, the API returns the events from 2 days before to 2 days after the request.
     */
    public static final class Eventos {

        private Eventos() {}

        /**
         * @param id           [required] Legislative body identifier (path param).
         * @param idTipoEvento [optional] One or more event types. See EventosRaw.CodTipoEvento.
         * @param dataInicio   [optional] Start of the range.
         * @param dataFim      [optional] End of the range.
         * @param pagina       [optional] Page number, starting at 1.
         * @param itens        [optional] Maximum number of items per page.
         * @param ordem        [optional] API default: ASC.
         * @param ordenarPor   [optional] Response field. API default: dataHoraInicio.
         */
        public record ClientRequestRaw(
                Long          id,
                List<Integer> idTipoEvento,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                String        ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/eventos"; }
        }

        /** Items reuse EventoRaw from EventosRaw (same format as /eventos). */
        public record ServerResponseRaw(
                List<EventoRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<EventoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/membros
     *
     * Without dates, returns the current members. A dissolved or not-installed legislative body returns
     * an empty list.
     */
    public static final class Membros {

        private Membros() {}

        /**
         * @param id         [required] Legislative body identifier (path param).
         * @param dataInicio [optional] Start of the range.
         * @param dataFim    [optional] End of the range.
         * @param pagina     [optional] Page number, starting at 1.
         * @param itens      [optional] Maximum number of items per page.
         */
        public record ClientRequestRaw(
                Long      id,
                LocalDate dataInicio,
                LocalDate dataFim,
                Integer   pagina,
                Integer   itens
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/membros"; }
        }

        public record ServerResponseRaw(
                List<MembroRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.MembroRaw> {
            /** titulo/codTitulo: e.g. "Titular" (101). A null dataFim means the position is still held. */
            public record MembroRaw(
                    Long      id,
                    String    uri,
                    String    nome,
                    String    siglaPartido,
                    String    uriPartido,
                    String    siglaUf,
                    Integer   idLegislatura,
                    String    urlFoto,
                    String    email,
                    String    titulo,
                    Integer   codTitulo,
                    LocalDate dataInicio,
                    LocalDate dataFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/votacoes
     *
     * Permanent legislative body: without dates, returns the voting events of the last 30 days; both dates
     * must be in the same year.
     * Temporary legislative body (e.g. special committee): without dates, returns all voting events.
     */
    public static final class Votacoes {

        private Votacoes() {}

        /** Same values as VotacoesRaw.Listar.OrdenarPor. */
        public enum OrdenarPor { id, idOrgao, siglaOrgao, idEvento, idProposicao, data, dataHoraRegistro, idProposicaoObjeto }

        /**
         * @param id           [required] Legislative body identifier (path param).
         * @param idProposicao [optional] One or more proposals voted on or affected by the voting event.
         * @param dataInicio   [optional] Start of the range. Must be in the same year as dataFim.
         * @param dataFim      [optional] End of the range. Must be in the same year as dataInicio.
         * @param pagina       [optional] Page number, starting at 1.
         * @param itens        [optional] Maximum number of items per page. API default and maximum: 100.
         * @param ordem        [optional] API default: DESC.
         * @param ordenarPor   [optional] API default: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                Long       id,
                List<Long> idProposicao,
                LocalDate  dataInicio,
                LocalDate  dataFim,
                Integer    pagina,
                Integer    itens,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/votacoes"; }
        }

        /** Items reuse VotacaoRaw from VotacoesRaw (same "Votacao" schema in the spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/orgaos/codSituacao
     */
    public static final class CodSituacao {

        private CodSituacao() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/orgaos/codSituacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesOrgao
     */
    public static final class SituacoesOrgao {

        private SituacoesOrgao() {}

        /** Endpoint without parameters. Returns the same content as /referencias/orgaos/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesOrgao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
