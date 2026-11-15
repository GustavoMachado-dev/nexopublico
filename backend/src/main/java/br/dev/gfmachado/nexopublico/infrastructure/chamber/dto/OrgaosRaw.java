package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.EventoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE ÓRGÃOS na API de Dados Abertos da Câmara.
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
 * Além de /orgaos/**, inclui os endpoints /referencias que a spec agrupa na seção Órgãos.
 * Os tipos de órgão (/referencias/orgaos/codTipoOrgao e /referencias/tiposOrgao) ficam em ReferenciasRaw.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class OrgaosRaw {

    private OrgaosRaw() {}

    /**
     * @api [METHOD :: GET] /orgaos
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, sigla, nome, apelido, codTipoOrgao, tipoOrgao, dataInicio, dataFim }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id           [opcional] Um ou mais ids de órgão.
         * @param sigla        [opcional] Uma ou mais siglas (ex.: CCJC, PLEN).
         * @param codTipoOrgao [opcional] Um ou mais códigos de tipo. Ver ReferenciasRaw.CodTipoOrgao.
         * @param dataInicio   [opcional] Início do intervalo em que o órgão esteve ativo.
         * @param dataFim      [opcional] Fim do intervalo em que o órgão esteve ativo.
         * @param pagina       [opcional] Número da página, a partir de 1.
         * @param itens        [opcional] Quantidade máxima de itens por página. Padrão da API: 100.
         * @param ordem        [opcional] Padrão da API: ASC.
         * @param ordenarPor   [opcional] Padrão da API: id.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<String>  sigla,
                List<Integer> codTipoOrgao,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos"; }
        }

        public record ServerResponseRaw(
                List<OrgaoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.OrgaoRaw> {
            /** Mesmo formato de EventosRaw.Listar.OrgaoRaw. nomeResumido pode ser null. */
            public record OrgaoRaw(
                    Long    id,
                    String  uri,
                    String  sigla,
                    String  nome,
                    String  apelido,
                    Long    codTipoOrgao,
                    String  tipoOrgao,
                    String  nomePublicacao,
                    String  nomeResumido
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador do órgão (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}"; }
        }

        public record ServerResponseRaw(
                OrgaoDetalheRaw dados,
                List<LinkRaw>   links
        ) implements ObjetoRaw<ServerResponseRaw.OrgaoDetalheRaw> {
            /**
             * Datas vêm sem segundos (ex.: "2020-03-20T00:00") e podem ser null; dataFim null indica órgão ativo.
             * casa veio "" em todas as respostas observadas. sala e urlWebsite podem ser null.
             */
            public record OrgaoDetalheRaw(
                    Long          id,
                    String        uri,
                    String        sigla,
                    String        nome,
                    String        apelido,
                    Long          codTipoOrgao,
                    String        tipoOrgao,
                    String        nomePublicacao,
                    String        nomeResumido,
                    LocalDateTime dataInicio,
                    LocalDateTime dataInstalacao,
                    LocalDateTime dataFim,
                    LocalDateTime dataFimOriginal,
                    String        casa,
                    String        sala,
                    String        urlWebsite
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/eventos
     *
     * Sem datas, a API retorna os eventos de 2 dias antes até 2 dias depois da requisição.
     */
    public static final class Eventos {

        private Eventos() {}

        /**
         * @param id           [obrigatório] Identificador do órgão (path param).
         * @param idTipoEvento [opcional] Um ou mais tipos de evento. Ver EventosRaw.CodTipoEvento.
         * @param dataInicio   [opcional] Início do intervalo.
         * @param dataFim      [opcional] Fim do intervalo.
         * @param pagina       [opcional] Número da página, a partir de 1.
         * @param itens        [opcional] Quantidade máxima de itens por página.
         * @param ordem        [opcional] Padrão da API: ASC.
         * @param ordenarPor   [opcional] Campo do retorno. Padrão da API: dataHoraInicio.
         */
        public record ClientRequestRaw(
                Long          id,
                List<Integer> idTipoEvento,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                String        ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/eventos"; }
        }

        /** Itens reutilizam EventoRaw da frente Eventos (mesmo formato de /eventos). */
        public record ServerResponseRaw(
                List<EventoRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<EventoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/membros
     *
     * Sem datas, retorna os membros atuais. Órgão extinto ou não instalado retorna lista vazia.
     */
    public static final class Membros {

        private Membros() {}

        /**
         * @param id         [obrigatório] Identificador do órgão (path param).
         * @param dataInicio [opcional] Início do intervalo.
         * @param dataFim    [opcional] Fim do intervalo.
         * @param pagina     [opcional] Número da página, a partir de 1.
         * @param itens      [opcional] Quantidade máxima de itens por página.
         */
        public record ClientRequestRaw(
                Long      id,
                LocalDate dataInicio,
                LocalDate dataFim,
                Integer   pagina,
                Integer   itens
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/membros"; }
        }

        public record ServerResponseRaw(
                List<MembroRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.MembroRaw> {
            /** titulo/codTitulo: ex. "Titular" (101). dataFim null indica cargo ainda ativo. */
            public record MembroRaw(
                    Long      id,
                    String    uri,
                    String    nome,
                    String    siglaPartido,
                    String    uriPartido,
                    String    siglaUf,
                    Integer   idLegislatura,
                    String    urlFoto,
                    String    email,
                    String    titulo,
                    Integer   codTitulo,
                    LocalDate dataInicio,
                    LocalDate dataFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /orgaos/{id}/votacoes
     *
     * Órgão permanente: sem datas, retorna as votações dos últimos 30 dias; as duas datas devem ser do mesmo ano.
     * Órgão temporário (ex.: comissão especial): sem datas, retorna todas as votações.
     */
    public static final class Votacoes {

        private Votacoes() {}

        /** Mesmos valores de VotacoesRaw.Listar.OrdenarPor. */
        public enum OrdenarPor { id, idOrgao, siglaOrgao, idEvento, idProposicao, data, dataHoraRegistro, idProposicaoObjeto }

        /**
         * @param id           [obrigatório] Identificador do órgão (path param).
         * @param idProposicao [opcional] Uma ou mais proposições objeto da votação ou afetadas por ela.
         * @param dataInicio   [opcional] Início do intervalo. Deve ser do mesmo ano de dataFim.
         * @param dataFim      [opcional] Fim do intervalo. Deve ser do mesmo ano de dataInicio.
         * @param pagina       [opcional] Número da página, a partir de 1.
         * @param itens        [opcional] Quantidade máxima de itens por página. Padrão e máximo da API: 100.
         * @param ordem        [opcional] Padrão da API: DESC.
         * @param ordenarPor   [opcional] Padrão da API: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                Long       id,
                List<Long> idProposicao,
                LocalDate  dataInicio,
                LocalDate  dataFim,
                Integer    pagina,
                Integer    itens,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/orgaos/{id}/votacoes"; }
        }

        /** Itens reutilizam VotacaoRaw da frente Votações (mesmo schema "Votacao" na spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/orgaos/codSituacao
     */
    public static final class CodSituacao {

        private CodSituacao() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/orgaos/codSituacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesOrgao
     */
    public static final class SituacoesOrgao {

        private SituacoesOrgao() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/orgaos/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesOrgao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
