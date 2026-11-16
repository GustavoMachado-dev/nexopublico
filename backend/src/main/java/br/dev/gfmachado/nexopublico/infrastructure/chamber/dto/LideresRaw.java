package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.time.LocalDate;
import java.util.List;

/**
 * "Raw" DTOs for the LEADERS section of the Chamber's Open Data API.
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
 * The spec does not declare Líderes in its list of sections: the section exists only as a secondary tag
 * of /legislaturas/{id}/lideres (also under Deputados and Legislaturas) and of /partidos/{id}/lideres
 * (also under Partidos). Both endpoints are defined only here.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class LideresRaw {

    private LideresRaw() {}

    /**
     * @api [METHOD :: GET] /legislaturas/{id}/lideres
     */
    public static final class PorLegislatura {

        private PorLegislatura() {}

        /**
         * @param id     [required] Legislative term number (path param).
         * @param pagina [optional] Page number, starting at 1.
         * @param itens  [optional] Maximum number of items per page.
         */
        public record ClientRequestRaw(
                Integer id,
                Integer pagina,
                Integer itens
        ) implements RequestRaw {
            @Override public String path() { return "/legislaturas/{id}/lideres"; }
        }

        public record ServerResponseRaw(
                List<LiderRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.LiderRaw> {
            /**
             * titulo: e.g. "Líder", "Vice-Líder", "Representante".
             * A null dataFim means the leadership is still active.
             */
            public record LiderRaw(
                    ParlamentarRaw parlamentar,
                    String         titulo,
                    BancadaRaw     bancada,
                    LocalDate      dataInicio,
                    LocalDate      dataFim
            ) {}

            public record ParlamentarRaw(
                    Long    id,
                    String  uri,
                    String  nome,
                    String  siglaPartido,
                    String  uriPartido,
                    String  siglaUf,
                    Integer idLegislatura,
                    String  email,
                    String  urlFoto
            ) {}

            /** tipo: e.g. "Partido Político", "Bloco Parlamentar", "Governo". */
            public record BancadaRaw(
                    String tipo,
                    String nome,
                    String uri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /partidos/{id}/lideres
     */
    public static final class PorPartido {

        private PorPartido() {}

        /**
         * @param id     [required] Party identifier (path param).
         * @param pagina [optional] Page number, starting at 1.
         * @param itens  [optional] Maximum number of items per page.
         */
        public record ClientRequestRaw(
                Long    id,
                Integer pagina,
                Integer itens
        ) implements RequestRaw {
            @Override public String path() { return "/partidos/{id}/lideres"; }
        }

        public record ServerResponseRaw(
                List<LiderRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.LiderRaw> {
            /**
             * titulo: e.g. "Líder", "Vice-Líder", "Líder Administrativo".
             * A null dataFim means the position is still held.
             */
            public record LiderRaw(
                    Long      id,
                    String    uri,
                    Integer   idLegislatura,
                    String    nome,
                    String    siglaPartido,
                    String    uriPartido,
                    String    siglaUf,
                    String    email,
                    String    urlFoto,
                    String    titulo,
                    Integer   codTitulo,
                    LocalDate dataInicio,
                    LocalDate dataFim
            ) {}
        }
    }
}
