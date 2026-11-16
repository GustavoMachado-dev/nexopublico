package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.util.List;

/**
 * "Raw" DTOs for the PARLIAMENTARY FRONTS section of the Chamber's Open Data API.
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
 * FrenteRaw (in Listar) is also used by DeputadosRaw.Frentes.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class FrentesRaw {

    private FrentesRaw() {}

    /**
     * @api [METHOD :: GET] /frentes
     *
     * Without idLegislatura, the API returns all parliamentary fronts created since 2003.
     */
    public static final class Listar {
        private Listar() {}

        /**
         * All fields are optional query params.
         *
         * @param idLegislatura [optional] One or more legislative terms.
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         */
        public record ClientRequestRaw(
                List<Integer> idLegislatura,
                Integer       pagina,
                Integer       itens
        ) implements RequestRaw {
            @Override public String path() { return "/frentes"; }
        }

        public record ServerResponseRaw(
                List<FrenteRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.FrenteRaw> {
            public record FrenteRaw(
                    Long    id,
                    String  uri,
                    String  titulo,
                    Integer idLegislatura
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /frentes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [required] Parliamentary front identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/frentes/{id}"; }
        }

        public record ServerResponseRaw(
                FrenteDetalheRaw dados,
                List<LinkRaw>    links
        ) implements ObjetoRaw<ServerResponseRaw.FrenteDetalheRaw> {
            /**
             * situacao is free text (e.g. "04/05/2023 - Recebido o REQ 1397/2023, ..."), not a code.
             * keywords, idSituacao and urlWebsite were null in every observed response.
             */
            public record FrenteDetalheRaw(
                    Long           id,
                    String         uri,
                    String         titulo,
                    Integer        idLegislatura,
                    String         telefone,
                    String         email,
                    String         keywords,
                    Integer        idSituacao,
                    String         situacao,
                    String         urlWebsite,
                    String         urlDocumento,
                    CoordenadorRaw coordenador
            ) {}

            /**
             * Same format as DeputadosRaw.Listar.DeputadoRaw. Older parliamentary fronts may carry only the name,
             * with the other fields null.
             */
            public record CoordenadorRaw(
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
     * @api [METHOD :: GET] /frentes/{id}/membros
     *
     * In joint (mixed) parliamentary fronts, only deputies are listed (senators do not appear).
     */
    public static final class Membros {

        private Membros() {}

        /** @param id [required] Parliamentary front identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/frentes/{id}/membros"; }
        }

        public record ServerResponseRaw(
                List<MembroRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.MembroRaw> {
            /**
             * titulo/codTitulo: e.g. "Coordenador" (14), "Membro" (1004).
             * dataInicio and dataFim kept as String: they were null in every response, format not confirmed.
             */
            public record MembroRaw(
                    Long    id,
                    String  uri,
                    String  nome,
                    String  siglaPartido,
                    String  uriPartido,
                    String  siglaUf,
                    Integer idLegislatura,
                    String  urlFoto,
                    String  email,
                    String  titulo,
                    Integer codTitulo,
                    String  dataInicio,
                    String  dataFim
            ) {}
        }
    }
}
