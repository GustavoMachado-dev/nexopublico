package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE PROPOSIÇÕES na API de Dados Abertos da Câmara.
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
 * Além de /proposicoes/**, inclui os endpoints /referencias que a spec agrupa na seção Proposições.
 *
 * Atenção: na spec, os schemas de resposta de /proposicoes/{id}, /proposicoes/{id}/tramitacoes e de
 * várias /referencias estão errados (genéricos ou de outras frentes). Os records abaixo foram
 * montados a partir de respostas reais da API.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class ProposicoesRaw {

    private ProposicoesRaw() {}

    /**
     * @api [METHOD :: GET] /proposicoes
     *
     * Sem filtros, a API retorna só as proposições apresentadas ou que tramitaram nos últimos 30 dias.
     * Se id, ano, dataApresentacaoInicio, dataApresentacaoFim ou autor forem informados, o intervalo
     * de tramitação só é aplicado quando dataInicio e/ou dataFim forem passados explicitamente.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, codTipo, siglaTipo, numero, ano }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id                     [opcional] Um ou mais ids de proposição.
         * @param siglaTipo              [opcional] Uma ou mais siglas de tipo (ex.: PL, PEC). Ver SiglaTipo.
         * @param numero                 [opcional] Um ou mais números oficiais (ex.: o 1234 de "PL 1234/2016").
         * @param ano                    [opcional] Um ou mais anos de apresentação (AAAA).
         * @param codTipo                [opcional] Um ou mais códigos de tipo. Ver SiglaTipo (campo cod).
         * @param idDeputadoAutor        [opcional] Um ou mais ids de deputado autor.
         * @param autor                  [opcional] Nome ou parte do nome do autor; a API exige o valor entre aspas.
         * @param siglaPartidoAutor      [opcional] Uma ou mais siglas de partido dos autores.
         * @param idPartidoAutor         [opcional] Id do partido dos autores.
         * @param siglaUfAutor           [opcional] Uma ou mais siglas de UF pela qual os autores foram eleitos.
         * @param keywords               [opcional] Uma ou mais palavras-chave do tema.
         * @param tramitacaoSenado       [opcional] true para trazer apenas proposições que já tramitaram no Senado.
         * @param dataInicio             [opcional] Início do intervalo de tramitação. Padrão da API: 30 dias atrás.
         * @param dataFim                [opcional] Fim do intervalo de tramitação. Padrão da API: hoje.
         * @param dataApresentacaoInicio [opcional] Início do intervalo de apresentação.
         * @param dataApresentacaoFim    [opcional] Fim do intervalo de apresentação.
         * @param codSituacao            [opcional] Um ou mais códigos de situação. Ver CodSituacao.
         * @param codTema                [opcional] Um ou mais códigos de tema. Ver CodTema.
         * @param pagina                 [opcional] Número da página, a partir de 1.
         * @param itens                  [opcional] Quantidade máxima de itens por página.
         * @param ordem                  [opcional] Padrão da API: ASC.
         * @param ordenarPor             [opcional] Padrão da API: id.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<String>  siglaTipo,
                List<Integer> numero,
                List<Integer> ano,
                List<Integer> codTipo,
                List<Long>    idDeputadoAutor,
                String        autor,
                List<String>  siglaPartidoAutor,
                Long          idPartidoAutor,
                List<String>  siglaUfAutor,
                List<String>  keywords,
                Boolean       tramitacaoSenado,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                LocalDate     dataApresentacaoInicio,
                LocalDate     dataApresentacaoFim,
                List<Integer> codSituacao,
                List<Integer> codTema,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes"; }
        }

        public record ServerResponseRaw(
                List<ProposicaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.ProposicaoRaw> {
            /** dataApresentacao vem sem segundos (ex.: "2020-07-03T16:28"). */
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
     * @api [METHOD :: GET] /proposicoes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador da proposição (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}"; }
        }

        public record ServerResponseRaw(
                ProposicaoDetalheRaw dados,
                List<LinkRaw>        links
        ) implements ObjetoRaw<ServerResponseRaw.ProposicaoDetalheRaw> {
            /** uriPropPrincipal, uriPropAnterior, uriPropPosterior, urnFinal, texto e justificativa costumam vir null. */
            public record ProposicaoDetalheRaw(
                    Long                id,
                    String              uri,
                    String              siglaTipo,
                    Integer             codTipo,
                    Integer             numero,
                    Integer             ano,
                    String              ementa,
                    LocalDateTime       dataApresentacao,
                    String              uriOrgaoNumerador,
                    StatusProposicaoRaw statusProposicao,
                    String              uriAutores,
                    String              descricaoTipo,
                    String              ementaDetalhada,
                    String              keywords,
                    String              uriPropPrincipal,
                    String              uriPropAnterior,
                    String              uriPropPosterior,
                    String              urlInteiroTeor,
                    String              urnFinal,
                    String              texto,
                    String              justificativa
            ) {}

            /** Último passo de tramitação; mesmo formato de Tramitacoes.TramitacaoRaw. codTipoTramitacao vem como String. */
            public record StatusProposicaoRaw(
                    LocalDateTime dataHora,
                    Integer       sequencia,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriUltimoRelator,
                    String        regime,
                    String        descricaoTramitacao,
                    String        codTipoTramitacao,
                    String        descricaoSituacao,
                    Integer       codSituacao,
                    String        despacho,
                    String        url,
                    String        ambito,
                    String        apreciacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/autores
     */
    public static final class Autores {

        private Autores() {}

        /** @param id [obrigatório] Identificador da proposição (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/autores"; }
        }

        public record ServerResponseRaw(
                List<AutorRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.AutorRaw> {
            /**
             * uri aponta para /deputados/{id} ou /orgaos/{id}, conforme o tipo do autor.
             * codTipo segue CodTipoAutor.
             */
            public record AutorRaw(
                    String  uri,
                    String  nome,
                    Long    codTipo,
                    String  tipo,
                    Integer ordemAssinatura,
                    Integer proponente
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/relacionadas
     */
    public static final class Relacionadas {

        private Relacionadas() {}

        /** @param id [obrigatório] Identificador da proposição (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/relacionadas"; }
        }

        public record ServerResponseRaw(
                List<ProposicaoRelacionadaRaw> dados,
                List<LinkRaw>                  links
        ) implements ListaRaw<ServerResponseRaw.ProposicaoRelacionadaRaw> {
            /** Diferente de Listar: aqui codTipo, numero e ano vêm como String (ano pode ser "0"). */
            public record ProposicaoRelacionadaRaw(
                    Long          id,
                    String        uri,
                    String        siglaTipo,
                    String        codTipo,
                    String        numero,
                    String        ano,
                    String        ementa,
                    LocalDateTime dataApresentacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/temas
     */
    public static final class Temas {

        private Temas() {}

        /** @param id [obrigatório] Identificador da proposição (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/temas"; }
        }

        public record ServerResponseRaw(
                List<TemaRaw> dados,
                List<LinkRaw> links
        ) implements ListaRaw<ServerResponseRaw.TemaRaw> {
            /** codTema segue CodTema. */
            public record TemaRaw(
                    Integer codTema,
                    String  tema,
                    Integer relevancia
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/tramitacoes
     */
    public static final class Tramitacoes {

        private Tramitacoes() {}

        /**
         * @param id         [obrigatório] Identificador da proposição (path param).
         * @param dataInicio [opcional] Início do intervalo de tramitação.
         * @param dataFim    [opcional] Fim do intervalo de tramitação.
         */
        public record ClientRequestRaw(
                Long      id,
                LocalDate dataInicio,
                LocalDate dataFim
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/tramitacoes"; }
        }

        /** Não paginado: retorna todo o histórico de uma vez. */
        public record ServerResponseRaw(
                List<TramitacaoRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.TramitacaoRaw> {
            /** uriUltimoRelator e url podem ser null. codTipoTramitacao vem como String (ver CodTipoTramitacao). */
            public record TramitacaoRaw(
                    LocalDateTime dataHora,
                    Integer       sequencia,
                    String        siglaOrgao,
                    String        uriOrgao,
                    String        uriUltimoRelator,
                    String        regime,
                    String        descricaoTramitacao,
                    String        codTipoTramitacao,
                    String        descricaoSituacao,
                    Integer       codSituacao,
                    String        despacho,
                    String        url,
                    String        ambito,
                    String        apreciacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /proposicoes/{id}/votacoes
     *
     * Atenção: para proposição sem votações a API responde 404 (code 6), não uma lista vazia.
     */
    public static final class Votacoes {

        private Votacoes() {}

        public enum OrdenarPor { id, dataHoraRegistro }

        /**
         * @param id         [obrigatório] Identificador da proposição (path param).
         * @param ordem      [opcional] Padrão da API: DESC.
         * @param ordenarPor [opcional] Padrão da API: dataHoraRegistro.
         */
        public record ClientRequestRaw(
                Long       id,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/proposicoes/{id}/votacoes"; }
        }

        /** Itens reutilizam VotacaoRaw da frente Votações (mesmo schema "Votacao" na spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codSituacao
     */
    public static final class CodSituacao {

        private CodSituacao() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codSituacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesProposicao
     */
    public static final class SituacoesProposicao {

        private SituacoesProposicao() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/proposicoes/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesProposicao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTema
     */
    public static final class CodTema {

        private CodTema() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTema"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTipoAutor
     */
    public static final class CodTipoAutor {

        private CodTipoAutor() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTipoAutor"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposAutor
     */
    public static final class TiposAutor {

        private TiposAutor() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/proposicoes/codTipoAutor. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposAutor"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/codTipoTramitacao
     */
    public static final class CodTipoTramitacao {

        private CodTipoTramitacao() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/codTipoTramitacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposTramitacao
     */
    public static final class TiposTramitacao {

        private TiposTramitacao() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/proposicoes/codTipoTramitacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposTramitacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes/siglaTipo
     */
    public static final class SiglaTipo {

        private SiglaTipo() {}

        /** Endpoint sem parâmetros. Aqui sigla vem preenchida (ex.: "PL") e cod é o codTipo. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes/siglaTipo"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposProposicao
     */
    public static final class TiposProposicao {

        private TiposProposicao() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/proposicoes/siglaTipo. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposProposicao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
