package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.GruposRaw.Listar.ServerResponseRaw.UltimoStatusRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE GRUPOS INTERPARLAMENTARES na API de Dados Abertos da Câmara.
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
 * Atenção: nesta frente vários campos numéricos/booleanos vêm como String
 * (subvencionado, grupoMisto e ativo = "0"/"1"; anoCriacao e idLegislatura = "2004", "55").
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class GruposRaw {

    private GruposRaw() {}

    /**
     * @api [METHOD :: GET] /grupos
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, idLegislatura }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param pagina     [opcional] Número da página, a partir de 1.
         * @param itens      [opcional] Quantidade máxima de itens por página.
         * @param ordem      [opcional] Padrão da API: ASC.
         * @param ordenarPor [opcional] Padrão da API: id.
         */
        public record ClientRequestRaw(
                Integer    pagina,
                Integer    itens,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/grupos"; }
        }

        public record ServerResponseRaw(
                List<GrupoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.GrupoRaw> {
            /** anoCriacao, resolucaoTitulo e resolucaoUri podem ser null; observacoes pode vir "". */
            public record GrupoRaw(
                    Long            id,
                    String          uri,
                    String          nome,
                    String          anoCriacao,
                    String          resolucaoTitulo,
                    String          resolucaoUri,
                    String          subvencionado,
                    String          grupoMisto,
                    String          ativo,
                    String          observacoes,
                    UltimoStatusRaw ultimoStatus
            ) {}

            /** O objeto sempre vem na listagem; todos os campos podem ser null. */
            public record UltimoStatusRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        presidenteNome,
                    String        presidenteUri,
                    String        oficioTitulo,
                    String        oficioUri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador do grupo (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}"; }
        }

        public record ServerResponseRaw(
                GrupoDetalheRaw dados,
                List<LinkRaw>   links
        ) implements ObjetoRaw<ServerResponseRaw.GrupoDetalheRaw> {
            /** No detalhe, ultimoStatus vem null e os dados ficam em ultimoStatusID. */
            public record GrupoDetalheRaw(
                    Long              id,
                    String            uri,
                    String            nome,
                    String            anoCriacao,
                    String            resolucaoTitulo,
                    String            resolucaoUri,
                    String            subvencionado,
                    String            grupoMisto,
                    String            ativo,
                    String            observacoes,
                    UltimoStatusRaw   ultimoStatus,
                    String            projetoTitulo,
                    String            projetoUri,
                    UltimoStatusIdRaw ultimoStatusID
            ) {}

            /** presidenteUri, oficioTitulo, oficioUri e oficioAutorUri podem ser null. */
            public record UltimoStatusIdRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        presidenteNome,
                    String        presidenteUri,
                    String        oficioTitulo,
                    String        oficioUri,
                    String        documento,
                    String        oficioAutorTipo,
                    String        oficioAutorNome,
                    String        oficioAutorUri,
                    LocalDateTime oficioDataApresentacao,
                    LocalDateTime oficioDataPublicacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}/historico
     */
    public static final class Historico {

        private Historico() {}

        /** @param id [obrigatório] Identificador do grupo (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}/historico"; }
        }

        public record ServerResponseRaw(
                List<HistoricoRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.HistoricoRaw> {
            /** documentoSGM, oficioTitulo, oficioAutorUri, oficioDataPublicacao e presidenteUri podem ser null. */
            public record HistoricoRaw(
                    String        idLegislatura,
                    LocalDateTime dataStatus,
                    String        documentoSGM,
                    String        oficioTitulo,
                    String        oficioAutorTipo,
                    String        oficioAutor,
                    String        oficioAutorUri,
                    LocalDateTime oficioDataApresentacao,
                    LocalDateTime oficioDataPublicacao,
                    String        presidente,
                    String        presidenteUri,
                    String        observacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /grupos/{id}/membros
     *
     * Sem datas, retorna os integrantes atuais. Lista vazia se o grupo não foi instalado na legislatura atual.
     */
    public static final class Membros {

        private Membros() {}

        public enum OrdenarPor { idLegislatura }

        /**
         * @param id         [obrigatório] Identificador do grupo (path param).
         * @param dataInicio [opcional] Início do intervalo.
         * @param dataFim    [opcional] Fim do intervalo.
         * @param ordem      [opcional] Padrão da API: ASC.
         * @param ordenarPor [opcional] Padrão da API: idLegislatura.
         */
        public record ClientRequestRaw(
                Long       id,
                LocalDate  dataInicio,
                LocalDate  dataFim,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/grupos/{id}/membros"; }
        }

        /** Cada item de "dados" é o próprio grupo, com a lista de membros dentro (na prática, um único item). */
        public record ServerResponseRaw(
                List<GrupoMembrosRaw> dados,
                List<LinkRaw>         links
        ) implements ListaRaw<ServerResponseRaw.GrupoMembrosRaw> {
            public record GrupoMembrosRaw(
                    Long            id,
                    String          nome,
                    List<MembroRaw> membros
            ) {}

            /**
             * tipo: ex. "Deputado(a)". cargo (ex.: "Presidente", "1º Vice-Presidente") e ordemEntrada podem ser null.
             * dataFim null indica participação ainda ativa.
             */
            public record MembroRaw(
                    String        idLegislatura,
                    Integer       ordemEntrada,
                    LocalDateTime dataInicio,
                    LocalDateTime dataFim,
                    String        nome,
                    String        tipo,
                    String        uri,
                    String        cargo
            ) {}
        }
    }
}
