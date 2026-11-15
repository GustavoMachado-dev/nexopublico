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
 * DTOs "Raw" da FRENTE DE LEGISLATURAS na API de Dados Abertos da Câmara.
 * Cada endpoint tem sua própria classe aninhada contendo:
 *   - ClientRequestRaw  -> parâmetros enviados à Câmara (nomes dos campos iguais aos da API)
 *   - ServerResponseRaw -> espelho exato do JSON retornado pela Câmara
 *
 * A URI de qualquer ClientRequestRaw é montada pelo CamaraQueryBuilder.
 *
 * Obrigatoriedade (conforme a spec):
 *   - [obrigatório] path params ({id}); null lança IllegalArgumentException no CamaraQueryBuilder.
 *   - [opcional]    todos os query params; null (ou lista vazia) é omitido da URI e a API aplica seu padrão.
 *
 * /legislaturas/{id}/mesa fica em DeputadosRaw.Mesa e /legislaturas/{id}/lideres em LideresRaw.PorLegislatura.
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
         * Todos os campos são query params e opcionais.
         *
         * @param id         [opcional] Um ou mais números de legislatura. Padrão da API: todas.
         * @param data       [opcional] Uma ou mais datas; retorna as legislaturas em curso nelas.
         * @param pagina     [opcional] Número da página, a partir de 1.
         * @param itens      [opcional] Quantidade máxima de itens por página.
         * @param ordem      [opcional] Padrão da API: DESC.
         * @param ordenarPor [opcional] Campo do retorno. Padrão da API: id.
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

        /** @param id [obrigatório] Número da legislatura (path param). */
        public record ClientRequestRaw(
                Integer id
        ) implements RequestRaw {
            @Override public String path() { return "/legislaturas/{id}"; }
        }

        /** Mesmos campos da listagem. */
        public record ServerResponseRaw(
                LegislaturaRaw dados,
                List<LinkRaw>  links
        ) implements ObjetoRaw<LegislaturaRaw> {}
    }
}
