package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.time.LocalDate;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE LÍDERES na API de Dados Abertos da Câmara.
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
 * A spec não declara Líderes na lista de seções: a seção só existe como tag secundária
 * de /legislaturas/{id}/lideres (também em Deputados e Legislaturas) e de /partidos/{id}/lideres
 * (também em Partidos). Os dois endpoints ficam definidos só aqui.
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
         * @param id     [obrigatório] Número da legislatura (path param).
         * @param pagina [opcional] Número da página, a partir de 1.
         * @param itens  [opcional] Quantidade máxima de itens por página.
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
            /** titulo: ex. "Líder", "Vice-Líder", "Representante". dataFim null indica liderança ainda ativa. */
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

            /** tipo: ex. "Partido Político", "Bloco Parlamentar", "Governo". */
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
         * @param id     [obrigatório] Identificador do partido (path param).
         * @param pagina [opcional] Número da página, a partir de 1.
         * @param itens  [opcional] Quantidade máxima de itens por página.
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
            /** titulo: ex. "Líder", "Vice-Líder", "Líder Administrativo". dataFim null indica cargo ainda ativo. */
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
