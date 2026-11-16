package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LegislaturasRaw.Listar.ServerResponseRaw.LegislaturaRaw;

import java.time.LocalDate;
import java.util.List;

/**
 * "Raw" DTOs for the LEGISLATIVE TERMS section of the Chamber's Open Data API.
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
 * /legislaturas/{id}/mesa lives in DeputadosRaw.Mesa and /legislaturas/{id}/lideres in LideresRaw.PorLegislatura.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class LegislaturasRaw {

    private LegislaturasRaw() {}

    /**
     * @api [METHOD :: GET] /legislaturas
     */
    public static final class Listar {
        private Listar() {}

        /**
         * All fields are optional query params.
         *
         * @param id         [optional] One or more legislative term numbers. API default: all.
         * @param data       [optional] One or more dates; returns the legislative terms in progress on them.
         * @param pagina     [optional] Page number, starting at 1.
         * @param itens      [optional] Maximum number of items per page.
         * @param ordem      [optional] API default: DESC.
         * @param ordenarPor [optional] Response field. API default: id.
         */
        public record ClientRequestRaw(
                List<Integer>   id,
                List<LocalDate> data,
                Integer         pagina,
                Integer         itens,
                Ordem           ordem,
                String          ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/legislaturas"; }
        }

        public record ServerResponseRaw(
                List<LegislaturaRaw> dados,
                List<LinkRaw>        links
        ) implements ListaRaw<LegislaturaRaw> {
            public record LegislaturaRaw(
                    Integer   id,
                    String    uri,
                    LocalDate dataInicio,
                    LocalDate dataFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /legislaturas/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Legislative term number (path param). */
        public record ClientRequestRaw(
                Integer id
        ) implements RequestRaw {
            @Override public String path() { return "/legislaturas/{id}"; }
        }

        /** Same fields as the listing. */
        public record ServerResponseRaw(
                LegislaturaRaw dados,
                List<LinkRaw>  links
        ) implements ObjetoRaw<LegislaturaRaw> {}
    }
}
