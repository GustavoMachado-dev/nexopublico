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
 * "Raw" DTOs for the PARTIES section of the Chamber's Open Data API.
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
 * /partidos/{id}/lideres, which the spec lists under the Partidos and Líderes sections, lives in
 * LideresRaw.PorPartido.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class PartidosRaw {

    private PartidosRaw() {}

    /**
     * @api [METHOD :: GET] /partidos
     *
     * Without parameters, returns only the parties with deputies currently in office.
     * A date range and non-coinciding legislative terms are added together.
     * The same acronym may belong to different parties in different legislative terms.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, sigla, nome, dataInicio, dataFim }

        /**
         * All fields are optional query params.
         *
         * @param sigla         [optional] One or more party acronyms.
         * @param idLegislatura [optional] One or more legislative terms.
         * @param dataInicio    [optional] Start of the range.
         * @param dataFim       [optional] End of the range.
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         * @param ordem         [optional] API default: ASC.
         * @param ordenarPor    [optional] API default: sigla.
         */
        public record ClientRequestRaw(
                List<String>  sigla,
                List<Integer> idLegislatura,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/partidos"; }
        }

        public record ServerResponseRaw(
                List<PartidoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<ServerResponseRaw.PartidoRaw> {
            public record PartidoRaw(
                    Long   id,
                    String sigla,
                    String nome,
                    String uri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /partidos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Party identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/partidos/{id}"; }
        }

        public record ServerResponseRaw(
                PartidoDetalheRaw dados,
                List<LinkRaw>     links
        ) implements ObjetoRaw<ServerResponseRaw.PartidoDetalheRaw> {
            /** numeroEleitoral, urlWebSite and urlFacebook were null in every observed response. */
            public record PartidoDetalheRaw(
                    Long      id,
                    String    sigla,
                    String    nome,
                    String    uri,
                    StatusRaw status,
                    Integer   numeroEleitoral,
                    String    urlLogo,
                    String    urlWebSite,
                    String    urlFacebook
            ) {}

            /**
             * idLegislatura, totalPosse and totalMembros come as String (e.g. "57", "68").
             * data (without seconds) may be null. uriMembros may be "" for dissolved parties.
             */
            public record StatusRaw(
                    LocalDateTime data,
                    String        idLegislatura,
                    String        situacao,
                    String        totalPosse,
                    String        totalMembros,
                    String        uriMembros,
                    LiderRaw      lider
            ) {}

            /** For dissolved parties the fields are "" or null. Note: here the field is uf, not siglaUf. */
            public record LiderRaw(
                    String  uri,
                    String  nome,
                    String  siglaPartido,
                    String  uriPartido,
                    String  uf,
                    Integer idLegislatura,
                    String  urlFoto
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /partidos/{id}/membros
     *
     * Equivalent to /deputados filtered by party, but also works for dissolved parties.
     */
    public static final class Membros {

        private Membros() {}

        public enum OrdenarPor { id, nome, siglaUf }

        /**
         * @param id            [required] Party identifier (path param).
         * @param dataInicio    [optional] Start of the range.
         * @param dataFim       [optional] End of the range.
         * @param idLegislatura [optional] One or more legislative terms.
         * @param ordenarPor    [optional] No documented default.
         * @param ordem         [optional] No documented default.
         * @param itens         [optional] Maximum number of items per page.
         * @param pagina        [optional] Page number, starting at 1.
         */
        public record ClientRequestRaw(
                Long          id,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                List<Integer> idLegislatura,
                OrdenarPor    ordenarPor,
                Ordem         ordem,
                Integer       itens,
                Integer       pagina
        ) implements RequestRaw {
            @Override public String path() { return "/partidos/{id}/membros"; }
        }

        public record ServerResponseRaw(
                List<DeputadoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<ServerResponseRaw.DeputadoRaw> {
            /** Same format as DeputadosRaw.Listar.DeputadoRaw. nome may be "". */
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
