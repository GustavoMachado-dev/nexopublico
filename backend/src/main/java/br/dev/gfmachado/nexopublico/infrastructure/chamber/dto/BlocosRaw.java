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
 * DTOs "Raw" da FRENTE DE BLOCOS na API de Dados Abertos da Câmara.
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
 * Blocos existem só até o fim da legislatura em que foram criados. Federações também aparecem aqui (federacao = true).
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class BlocosRaw {

    private BlocosRaw() {}

    /**
     * @api [METHOD :: GET] /blocos
     *
     * Sem idLegislatura, a API retorna só os blocos em atividade no momento da requisição.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { idLegislatura, id, nome }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id            [opcional] Um ou mais ids de bloco.
         * @param idLegislatura [opcional] Uma ou mais legislaturas; inclui blocos já extintos nelas.
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param ordem         [opcional] Padrão da API: ASC.
         * @param ordenarPor    [opcional] Padrão da API: nome.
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
            /** Atenção: id e idLegislatura vêm como String (ex.: "590", "57"). */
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

        /** @param id [obrigatório] Identificador do bloco (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/blocos/{id}"; }
        }

        /** Mesmos campos da listagem (a spec documenta "dados" como lista, mas a API retorna um objeto). */
        public record ServerResponseRaw(
                BlocoRaw      dados,
                List<LinkRaw> links
        ) implements ObjetoRaw<BlocoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /blocos/{id}/partidos
     *
     * Pode vir vazia (ex.: blocos já extintos ou de um só partido).
     */
    public static final class Partidos {

        private Partidos() {}

        /**
         * @param id   [obrigatório] Identificador do bloco (path param).
         * @param data [opcional] Momento (AAAA-MM-DDTHH:mm) da composição desejada. Padrão da API: agora.
         *             Nos testes, o valor não alterou o resultado (só valida o formato; inválido = 400).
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
             * Atenção (bug da API): id e uri vêm com o id do BLOCO, não do partido
             * (ex.: PT aparece com id 584 em vez de 36844). Identificar o partido pela sigla.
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
