package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.BlocosRaw.Listar.ServerResponseRaw.BlocoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.time.LocalDateTime;
import java.util.List;

/**
 * "Raw" DTOs for the BLOCS section of the Chamber's Open Data API.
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
 * Blocs exist only until the end of the legislative term in which they were created. Party federations also
 * appear here (federacao = true).
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class BlocosRaw {

    private BlocosRaw() {}

    /**
     * @api [METHOD :: GET] /blocos
     *
     * Without idLegislatura, the API returns only the blocs active at the time of the request.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { idLegislatura, id, nome }

        /**
         * All fields are optional query params.
         *
         * @param id            [optional] One or more bloc ids.
         * @param idLegislatura [optional] One or more legislative terms; includes blocs already dissolved in them.
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         * @param ordem         [optional] API default: ASC.
         * @param ordenarPor    [optional] API default: nome.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<Integer> idLegislatura,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/blocos"; }
        }

        public record ServerResponseRaw(
                List<BlocoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<BlocoRaw> {
            /** Note: id and idLegislatura come as String (e.g. "590", "57"). */
            public record BlocoRaw(
                    String  id,
                    String  uri,
                    String  nome,
                    String  idLegislatura,
                    Boolean federacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /blocos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Bloc identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/blocos/{id}"; }
        }

        /** Same fields as the listing (the spec documents "dados" as a list, but the API returns an object). */
        public record ServerResponseRaw(
                BlocoRaw      dados,
                List<LinkRaw> links
        ) implements ObjetoRaw<BlocoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /blocos/{id}/partidos
     *
     * May be empty (e.g. blocs already dissolved or made up of a single party).
     */
    public static final class Partidos {

        private Partidos() {}

        /**
         * @param id   [required] Bloc identifier (path param).
         * @param data [optional] Point in time (YYYY-MM-DDTHH:mm) of the desired composition. API default: now.
         *             In tests, the value did not change the result (it only validates the format; invalid = 400).
         */
        public record ClientRequestRaw(
                Long          id,
                LocalDateTime data
        ) implements RequestRaw {
            @Override public String path() { return "/blocos/{id}/partidos"; }
        }

        public record ServerResponseRaw(
                List<PartidoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<ServerResponseRaw.PartidoRaw> {
            /**
             * Note (API bug): id and uri carry the BLOC's id, not the party's
             * (e.g. PT appears with id 584 instead of 36844). Identify the party by its acronym (sigla).
             */
            public record PartidoRaw(
                    Long   id,
                    String sigla,
                    String nome,
                    String uri
            ) {}
        }
    }
}
