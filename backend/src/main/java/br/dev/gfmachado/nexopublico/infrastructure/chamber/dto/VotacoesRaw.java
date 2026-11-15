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
 * DTOs "Raw" da FRENTE DE VOTAÇÕES na API de Dados Abertos da Câmara.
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
 * O id de votação é alfanumérico (ex.: "2310837-8"). Id inexistente responde 404 em todos os endpoints.
 *
 * Tutorial oficial: https://dadosabertos.camara.leg.br/howtouse/2020-02-07-dados-votacoes.html
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class VotacoesRaw {

    private VotacoesRaw() {}

    /**
     * @api [METHOD :: GET] /votacoes
     *
     * Sem dataInicio/dataFim, a API retorna só as votações dos últimos 30 dias.
     * As duas datas precisam ser do mesmo ano. Só dataInicio: até o fim daquele ano.
     * Só dataFim: desde 1º de janeiro daquele ano. idEvento ignora o intervalo de datas.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, idOrgao, siglaOrgao, idEvento, idProposicao, data, dataHoraRegistro, idProposicaoObjeto }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id           [opcional] Um ou mais ids (alfanuméricos) de votação.
         * @param idProposicao [opcional] Uma ou mais proposições que foram objeto da votação ou foram afetadas por ela.
         * @param idEvento     [opcional] Um ou mais eventos (deliberativos) em que as votações ocorreram.
         * @param idOrgao      [opcional] Um ou mais órgãos da Câmara.
         * @param dataInicio   [opcional] Início do intervalo. Deve ser do mesmo ano de dataFim.
         * @param dataFim      [opcional] Fim do intervalo. Deve ser do mesmo ano de dataInicio.
         * @param pagina       [opcional] Número da página, a partir de 1.
         * @param itens        [opcional] Quantidade máxima de itens por página. Padrão e máximo da API: 100.
         * @param ordem        [opcional] Padrão da API: DESC.
         * @param ordenarPor   [opcional] Padrão da API: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                List<String> id,
                List<Long>   idProposicao,
                List<Long>   idEvento,
                List<Long>   idOrgao,
                LocalDate    dataInicio,
                LocalDate    dataFim,
                Integer      pagina,
                Integer      itens,
                Ordem        ordem,
                OrdenarPor   ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes"; }
        }

        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<ServerResponseRaw.VotacaoRaw> {
            /**
             * Também usado por ProposicoesRaw.Votacoes (mesmo schema "Votacao" na spec).
             * aprovacao: 1 = aprovada, 0 = rejeitada, null quando não se aplica (ex.: destaque com "Mantido o texto").
             * uriEvento, proposicaoObjeto e uriProposicaoObjeto podem ser null; sem proposicaoObjeto,
             * consultar BuscarPorId.objetosPossiveis.
             */
            public record VotacaoRaw(
                    String        id,
                    String        uri,
                    LocalDate     data,
                    LocalDateTime dataHoraRegistro,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriEvento,
                    String        proposicaoObjeto,
                    String        uriProposicaoObjeto,
                    String        descricao,
                    Integer       aprovacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /votacoes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador alfanumérico da votação (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}"; }
        }

        public record ServerResponseRaw(
                VotacaoDetalheRaw dados,
                List<LinkRaw>     links
        ) implements ObjetoRaw<ServerResponseRaw.VotacaoDetalheRaw> {
            /**
             * uriEvento/idEvento, descUltimaAberturaVotacao e dataHoraUltimaAberturaVotacao podem ser null.
             * objetosPossiveis: candidatas a objeto da votação (pode vir vazia).
             */
            public record VotacaoDetalheRaw(
                    String                          id,
                    String                          uri,
                    LocalDate                       data,
                    LocalDateTime                   dataHoraRegistro,
                    String                          siglaOrgao,
                    String                          uriOrgao,
                    Long                            idOrgao,
                    String                          uriEvento,
                    Long                            idEvento,
                    String                          descricao,
                    Integer                         aprovacao,
                    String                          descUltimaAberturaVotacao,
                    LocalDateTime                   dataHoraUltimaAberturaVotacao,
                    UltimaApresentacaoProposicaoRaw ultimaApresentacaoProposicao,
                    List<EfeitoRegistradoRaw>       efeitosRegistrados,
                    List<ProposicaoRaw>             objetosPossiveis,
                    List<ProposicaoRaw>             proposicoesAfetadas
            ) {}

            /** O objeto sempre vem; sem dados, todos os campos são null. */
            public record UltimaApresentacaoProposicaoRaw(
                    LocalDateTime dataHoraRegistro,
                    String        descricao,
                    String        uriProposicaoCitada
            ) {}

            /** Datas vêm sem segundos (ex.: "2023-04-25T13:55"). */
            public record EfeitoRegistradoRaw(
                    String        uriProposicao,
                    String        tituloProposicao,
                    String        descResultado,
                    LocalDateTime dataHoraResultado,
                    String        descUltimaAberturaVotacao,
                    LocalDateTime dataHoraUltimaAberturaVotacao,
                    String        descUltimaApresentacaoProposicao,
                    LocalDateTime dataHoraUltimaApresentacaoProposicao,
                    String        uriProposicaoCitada,
                    String        tituloProposicaoCitada
            ) {}

            /** Mesmo formato de ProposicoesRaw.Listar.ProposicaoRaw. ano pode ser 0 e ementa vazia (ex.: substitutivos). */
            public record ProposicaoRaw(
                    Long          id,
                    String        uri,
                    String        siglaTipo,
                    Integer       codTipo,
                    Integer       numero,
                    Integer       ano,
                    String        ementa,
                    LocalDateTime dataApresentacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /votacoes/{id}/orientacoes
     *
     * Só há dados de orientações em votações do Plenário; nas demais, retorna lista vazia.
     */
    public static final class Orientacoes {

        private Orientacoes() {}

        /** @param id [obrigatório] Identificador alfanumérico da votação (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}/orientacoes"; }
        }

        public record ServerResponseRaw(
                List<OrientacaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.OrientacaoRaw> {
            /**
             * codTipoLideranca: "P" = partido; "B" = bloco, federação ou liderança (Governo, Maioria, Minoria, Oposição).
             * orientacaoVoto: ex. "Sim", "Não"; pode vir "" (vazio).
             * codPartidoBloco e uriPartidoBloco vêm null quando codTipoLideranca = "B".
             */
            public record OrientacaoRaw(
                    String orientacaoVoto,
                    String codTipoLideranca,
                    String siglaPartidoBloco,
                    Long   codPartidoBloco,
                    String uriPartidoBloco
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /votacoes/{id}/votos
     *
     * Só votações nominais e abertas têm votos; simbólicas retornam lista vazia (salvo registros
     * pedidos pelos parlamentares). Ausentes não são listados. Não paginado.
     */
    public static final class Votos {

        private Votos() {}

        /** @param id [obrigatório] Identificador alfanumérico da votação (path param). */
        public record ClientRequestRaw(
                String id
        ) implements RequestRaw {
            @Override public String path() { return "/votacoes/{id}/votos"; }
        }

        public record ServerResponseRaw(
                List<VotoRaw> dados,
                List<LinkRaw> links
        ) implements ListaRaw<ServerResponseRaw.VotoRaw> {
            /**
             * tipoVoto: ex. "Sim", "Não", "Artigo 17" (Presidente da Câmara, que não vota).
             * O nome deputado_ (com underscore) é o mesmo do JSON da API.
             */
            public record VotoRaw(
                    String        tipoVoto,
                    LocalDateTime dataRegistroVoto,
                    DeputadoRaw   deputado_
            ) {}

            /** Mesmo formato de DeputadosRaw.Listar.DeputadoRaw. email pode ser null. */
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
