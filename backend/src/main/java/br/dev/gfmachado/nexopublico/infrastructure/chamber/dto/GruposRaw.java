package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.GruposRaw.Listar.ServerResponseRaw.UltimoStatusRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * "Raw" DTOs for the INTERPARLIAMENTARY GROUPS section of the Chamber's Open Data API.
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
 * Note: in this section several numeric/boolean fields come as String
 * (subvencionado, grupoMisto and ativo = "0"/"1"; anoCriacao and idLegislatura = "2004", "55").
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class GruposRaw {

    private GruposRaw() {}

    /**
     * @api [METHOD :: GET] /grupos
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, idLegislatura }

        /**
         * All fields are optional query params.
         *
         * @param pagina     [optional] Page number, starting at 1.
         * @param itens      [optional] Maximum number of items per page.
         * @param ordem      [optional] API default: ASC.
         * @param ordenarPor [optional] API default: id.
         */
        public record ClientRequestRaw(
                Integer    pagina,
                Integer    itens,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/grupos"; }
        }

        public record ServerResponseRaw(
                List<GrupoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.GrupoRaw> {
            /** anoCriacao, resolucaoTitulo and resolucaoUri may be null; observacoes may be "". */
            public record GrupoRaw(
                    Long            id,
                    String          uri,
                    String          nome,
                    String          anoCriacao,
                    String          resolucaoTitulo,
                    String          resolucaoUri,
                    String          subvencionado,
                    String          grupoMisto,
                    String          ativo,
                    String          observacoes,
                    UltimoStatusRaw ultimoStatus
            ) {}

            /** The object is always present in the listing; all fields may be null. */
            public record UltimoStatusRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        presidenteNome,
                    String        presidenteUri,
                    String        oficioTitulo,
                    String        oficioUri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Group identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}"; }
        }

        public record ServerResponseRaw(
                GrupoDetalheRaw dados,
                List<LinkRaw>   links
        ) implements ObjetoRaw<ServerResponseRaw.GrupoDetalheRaw> {
            /** In the detail, ultimoStatus is null and the data is in ultimoStatusID. */
            public record GrupoDetalheRaw(
                    Long              id,
                    String            uri,
                    String            nome,
                    String            anoCriacao,
                    String            resolucaoTitulo,
                    String            resolucaoUri,
                    String            subvencionado,
                    String            grupoMisto,
                    String            ativo,
                    String            observacoes,
                    UltimoStatusRaw   ultimoStatus,
                    String            projetoTitulo,
                    String            projetoUri,
                    UltimoStatusIdRaw ultimoStatusID
            ) {}

            /** presidenteUri, oficioTitulo, oficioUri and oficioAutorUri may be null. */
            public record UltimoStatusIdRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        presidenteNome,
                    String        presidenteUri,
                    String        oficioTitulo,
                    String        oficioUri,
                    String        documento,
                    String        oficioAutorTipo,
                    String        oficioAutorNome,
                    String        oficioAutorUri,
                    LocalDateTime oficioDataApresentacao,
                    LocalDateTime oficioDataPublicacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}/historico
     */
    public static final class Historico {

        private Historico() {}

        /** @param id [required] Group identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}/historico"; }
        }

        public record ServerResponseRaw(
                List<HistoricoRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.HistoricoRaw> {
            /** documentoSGM, oficioTitulo, oficioAutorUri, oficioDataPublicacao and presidenteUri may be null. */
            public record HistoricoRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        documentoSGM,
                    String        oficioTitulo,
                    String        oficioAutorTipo,
                    String        oficioAutor,
                    String        oficioAutorUri,
                    LocalDateTime oficioDataApresentacao,
                    LocalDateTime oficioDataPublicacao,
                    String        presidente,
                    String        presidenteUri,
                    String        observacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}/membros
     *
     * Without dates, returns the current members. Empty list if the group was not installed in the
     * current legislative term.
     */
    public static final class Membros {

        private Membros() {}

        public enum OrdenarPor { idLegislatura }

        /**
         * @param id         [required] Group identifier (path param).
         * @param dataInicio [optional] Start of the range.
         * @param dataFim    [optional] End of the range.
         * @param ordem      [optional] API default: ASC.
         * @param ordenarPor [optional] API default: idLegislatura.
         */
        public record ClientRequestRaw(
                Long       id,
                LocalDate  dataInicio,
                LocalDate  dataFim,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}/membros"; }
        }

        /** Each item of "dados" is the group itself, with the member list inside (in practice, a single item). */
        public record ServerResponseRaw(
                List<GrupoMembrosRaw> dados,
                List<LinkRaw>         links
        ) implements ListaRaw<ServerResponseRaw.GrupoMembrosRaw> {
            public record GrupoMembrosRaw(
                    Long            id,
                    String          nome,
                    List<MembroRaw> membros
            ) {}

            /**
             * tipo: e.g. "Deputado(a)". cargo (e.g. "Presidente", "1º Vice-Presidente") and ordemEntrada may be null.
             * A null dataFim means the membership is still active.
             */
            public record MembroRaw(
                    String        idLegislatura,
                    Integer       ordemEntrada,
                    LocalDateTime dataInicio,
                    LocalDateTime dataFim,
                    String        nome,
                    String        tipo,
                    String        uri,
                    String        cargo
            ) {}
        }
    }
}
