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
 * DTOs "Raw" da FRENTE DE PARTIDOS na API de Dados Abertos da Câmara.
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
 * /partidos/{id}/lideres, que a spec lista nas seções Partidos e Líderes, fica em LideresRaw.PorPartido.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class PartidosRaw {

    private PartidosRaw() {}

    /**
     * @api [METHOD :: GET] /partidos
     *
     * Sem parâmetros, retorna só os partidos com deputados em exercício no momento.
     * Intervalo de datas e legislaturas não coincidentes são somados.
     * A mesma sigla pode pertencer a partidos diferentes em legislaturas diferentes.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, sigla, nome, dataInicio, dataFim }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param sigla         [opcional] Uma ou mais siglas de partido.
         * @param idLegislatura [opcional] Uma ou mais legislaturas.
         * @param dataInicio    [opcional] Início do intervalo.
         * @param dataFim       [opcional] Fim do intervalo.
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param ordem         [opcional] Padrão da API: ASC.
         * @param ordenarPor    [opcional] Padrão da API: sigla.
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

        /** @param id [obrigatório] Identificador do partido (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/partidos/{id}"; }
        }

        public record ServerResponseRaw(
                PartidoDetalheRaw dados,
                List<LinkRaw>     links
        ) implements ObjetoRaw<ServerResponseRaw.PartidoDetalheRaw> {
            /** numeroEleitoral, urlWebSite e urlFacebook vieram null em todas as respostas observadas. */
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
             * idLegislatura, totalPosse e totalMembros vêm como String (ex.: "57", "68").
             * data (sem segundos) pode ser null. uriMembros pode vir "" em partidos extintos.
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

            /** Em partidos extintos os campos vêm "" ou null. Atenção: aqui o campo é uf, não siglaUf. */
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
     * Equivale a /deputados filtrado por partido, mas funciona também para partidos extintos.
     */
    public static final class Membros {

        private Membros() {}

        public enum OrdenarPor { id, nome, siglaUf }

        /**
         * @param id            [obrigatório] Identificador do partido (path param).
         * @param dataInicio    [opcional] Início do intervalo.
         * @param dataFim       [opcional] Fim do intervalo.
         * @param idLegislatura [opcional] Uma ou mais legislaturas.
         * @param ordenarPor    [opcional] Sem padrão documentado.
         * @param ordem         [opcional] Sem padrão documentado.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param pagina        [opcional] Número da página, a partir de 1.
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
            /** Mesmo formato de DeputadosRaw.Listar.DeputadoRaw. nome pode vir "". */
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
