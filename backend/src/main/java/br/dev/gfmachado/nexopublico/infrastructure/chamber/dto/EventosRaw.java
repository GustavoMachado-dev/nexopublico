package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Deputados.ServerResponseRaw.DeputadoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.LocalCamaraRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.OrgaoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * "Raw" DTOs for the EVENTS section of the Chamber's Open Data API.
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
 * Besides /eventos/**, includes the /referencias endpoints the spec groups under the Eventos section.
 * EventoRaw, OrgaoRaw and LocalCamaraRaw (in Listar) are also used by DeputadosRaw.Eventos.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class EventosRaw {

    private EventosRaw() {}

    /**
     * @api [METHOD :: GET] /eventos
     *
     * Without date/time parameters, the API returns the events of the previous 5 days, the current day
     * and the next 5 days.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, dataHoraInicio, dataHoraFim, descricaoSituacao, descricaoTipo, titulo }

        /**
         * All fields are optional query params.
         *
         * @param id            [optional] One or more event ids.
         * @param codTipoEvento [optional] One or more event type codes. See CodTipoEvento.
         * @param codSituacao   [optional] One or more event status codes. See CodSituacaoEvento.
         * @param codTipoOrgao  [optional] One or more type codes of the organizing legislative body.
         * @param idOrgao       [optional] One or more legislative body ids.
         * @param dataInicio    [optional] Start of the range.
         * @param dataFim       [optional] End of the range.
         * @param horaInicio    [optional] Start time (hh:mm, Brasília time). Use without seconds.
         * @param horaFim       [optional] End time (hh:mm, Brasília time). Use without seconds.
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         * @param ordem         [optional] API default: ASC.
         * @param ordenarPor    [optional] API default: dataHoraInicio.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<Integer> codTipoEvento,
                List<Integer> codSituacao,
                List<Integer> codTipoOrgao,
                List<Long>    idOrgao,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                LocalTime     horaInicio,
                LocalTime     horaFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/eventos"; }
        }

        public record ServerResponseRaw(
                List<EventoRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.EventoRaw> {
            /**
             * situacao: e.g. "Convocada", "Cancelada", "Encerrada", "Encerrada (Final)".
             * dataHoraFim, localExterno and urlRegistro may be null.
             */
            public record EventoRaw(
                    Long           id,
                    String         uri,
                    LocalDateTime  dataHoraInicio,
                    LocalDateTime  dataHoraFim,
                    String         situacao,
                    String         descricaoTipo,
                    String         descricao,
                    String         localExterno,
                    List<OrgaoRaw> orgaos,
                    LocalCamaraRaw localCamara,
                    String         urlRegistro
            ) {}

            /** nomeResumido may be null. */
            public record OrgaoRaw(
                    Long   id,
                    String uri,
                    String sigla,
                    String nome,
                    String apelido,
                    Long   codTipoOrgao,
                    String tipoOrgao,
                    String nomePublicacao,
                    String nomeResumido
            ) {}

            /** The object is always present; outside the Chamber (localExterno filled in), all fields are null. */
            public record LocalCamaraRaw(
                    String nome,
                    String predio,
                    String sala,
                    String andar
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Event identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}"; }
        }

        public record ServerResponseRaw(
                EventoDetalheRaw dados,
                List<LinkRaw>    links
        ) implements ObjetoRaw<ServerResponseRaw.EventoDetalheRaw> {
            /**
             * uriDeputados, uriConvidados and fases were null in every observed response
             * (use Deputados for the participants). urlDocumentoPauta points to /eventos/{id}/pauta.
             */
            public record EventoDetalheRaw(
                    Long                  id,
                    String                uri,
                    LocalDateTime         dataHoraInicio,
                    LocalDateTime         dataHoraFim,
                    String                situacao,
                    String                descricaoTipo,
                    String                descricao,
                    String                localExterno,
                    List<OrgaoRaw>        orgaos,
                    List<RequerimentoRaw> requerimentos,
                    LocalCamaraRaw        localCamara,
                    String                urlDocumentoPauta,
                    String                urlRegistro,
                    String                uriDeputados,
                    String                uriConvidados,
                    String                fases
            ) {}

            /** Motion that originated the event (e.g. "REQ 27/2025 CME"); uri points to /proposicoes/{id}. */
            public record RequerimentoRaw(
                    String titulo,
                    String uri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}/deputados
     *
     * Past event: deputies who registered attendance. Future event: deputies expected to
     * take part (guests or members of the responsible legislative bodies).
     */
    public static final class Deputados {

        private Deputados() {}

        /** @param id [required] Event identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/deputados"; }
        }

        public record ServerResponseRaw(
                List<DeputadoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<DeputadoRaw> {
            /**
             * Same format as DeputadosRaw.Listar.DeputadoRaw. Also used in Pauta.relator.
             * email, siglaPartido and uriPartido may be null.
             */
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

    /**
     * @api [METHOD :: GET] /eventos/{id}/orgaos
     *
     * Same content as the orgaos field of BuscarPorId.
     */
    public static final class Orgaos {

        private Orgaos() {}

        /** @param id [required] Event identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/orgaos"; }
        }

        public record ServerResponseRaw(
                List<OrgaoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<OrgaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}/pauta
     *
     * Only deliberative events have an agenda (pauta); for the others, returns an empty list.
     */
    public static final class Pauta {

        private Pauta() {}

        /** @param id [required] Event identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/pauta"; }
        }

        public record ServerResponseRaw(
                List<ItemPautaRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.ItemPautaRaw> {
            /**
             * The names proposicao_ and proposicaoRelacionada_ (with underscore) are the same as in the API's JSON.
             * relator, textoParecer, proposicaoRelacionada_, uriVotacao and situacaoItem may be null.
             * uriVotacao comes with a trailing slash (e.g. ".../votacoes/2344938-42/").
             */
            public record ItemPautaRaw(
                    Integer                  ordem,
                    String                   topico,
                    String                   regime,
                    Integer                  codRegime,
                    String                   titulo,
                    ProposicaoRaw            proposicao_,
                    DeputadoRaw              relator,
                    String                   textoParecer,
                    ProposicaoRelacionadaRaw proposicaoRelacionada_,
                    String                   uriVotacao,
                    String                   situacaoItem
            ) {}

            /** Same format as ProposicoesRaw.Listar.ProposicaoRaw. */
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

            /**
             * Same format as ProposicoesRaw.Relacionadas: codTipo, numero and ano come as String.
             * dataApresentacao is usually null.
             */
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
     * @api [METHOD :: GET] /eventos/{id}/votacoes
     *
     * Only deliberative events have voting events; for the others, returns an empty list.
     */
    public static final class Votacoes {

        private Votacoes() {}

        /** @param id [required] Event identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/votacoes"; }
        }

        /** Items reuse VotacaoRaw from VotacoesRaw (same "Votacao" schema in the spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/eventos/codSituacaoEvento
     */
    public static final class CodSituacaoEvento {

        private CodSituacaoEvento() {}

        /** Endpoint without parameters. Note: nome comes with trailing spaces (e.g. "Convocada                "). */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos/codSituacaoEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesEvento
     */
    public static final class SituacoesEvento {

        private SituacoesEvento() {}

        /** Endpoint without parameters. Returns the same content as /referencias/eventos/codSituacaoEvento. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/eventos/codTipoEvento
     */
    public static final class CodTipoEvento {

        private CodTipoEvento() {}

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos/codTipoEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposEvento
     */
    public static final class TiposEvento {

        private TiposEvento() {}

        /** Endpoint without parameters. Returns the same content as /referencias/eventos/codTipoEvento. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
