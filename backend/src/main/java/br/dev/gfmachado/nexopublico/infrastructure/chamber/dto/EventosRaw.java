package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Deputados.ServerResponseRaw.DeputadoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.LocalCamaraRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.OrgaoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw.Listar.ServerResponseRaw.VotacaoRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE EVENTOS na API de Dados Abertos da Câmara.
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
 * Além de /eventos/**, inclui os endpoints /referencias que a spec agrupa na seção Eventos.
 * EventoRaw, OrgaoRaw e LocalCamaraRaw (em Listar) também são usados por DeputadosRaw.Eventos.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class EventosRaw {

    private EventosRaw() {}

    /**
     * @api [METHOD :: GET] /eventos
     *
     * Sem parâmetros de data/hora, a API retorna os eventos dos 5 dias anteriores, do dia atual
     * e dos 5 dias seguintes.
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, dataHoraInicio, dataHoraFim, descricaoSituacao, descricaoTipo, titulo }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id            [opcional] Um ou mais ids de evento.
         * @param codTipoEvento [opcional] Um ou mais códigos de tipo de evento. Ver CodTipoEvento.
         * @param codSituacao   [opcional] Um ou mais códigos de situação de evento. Ver CodSituacaoEvento.
         * @param codTipoOrgao  [opcional] Um ou mais códigos de tipo de órgão realizador.
         * @param idOrgao       [opcional] Um ou mais ids de órgão.
         * @param dataInicio    [opcional] Início do intervalo.
         * @param dataFim       [opcional] Fim do intervalo.
         * @param horaInicio    [opcional] Hora inicial (hh:mm, horário de Brasília). Usar sem segundos.
         * @param horaFim       [opcional] Hora final (hh:mm, horário de Brasília). Usar sem segundos.
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param ordem         [opcional] Padrão da API: ASC.
         * @param ordenarPor    [opcional] Padrão da API: dataHoraInicio.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                List<Integer> codTipoEvento,
                List<Integer> codSituacao,
                List<Integer> codTipoOrgao,
                List<Long>    idOrgao,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                LocalTime     horaInicio,
                LocalTime     horaFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/eventos"; }
        }

        public record ServerResponseRaw(
                List<EventoRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.EventoRaw> {
            /**
             * situacao: ex. "Convocada", "Cancelada", "Encerrada", "Encerrada (Final)".
             * dataHoraFim, localExterno e urlRegistro podem ser null.
             */
            public record EventoRaw(
                    Long           id,
                    String         uri,
                    LocalDateTime  dataHoraInicio,
                    LocalDateTime  dataHoraFim,
                    String         situacao,
                    String         descricaoTipo,
                    String         descricao,
                    String         localExterno,
                    List<OrgaoRaw> orgaos,
                    LocalCamaraRaw localCamara,
                    String         urlRegistro
            ) {}

            /** nomeResumido pode ser null. */
            public record OrgaoRaw(
                    Long   id,
                    String uri,
                    String sigla,
                    String nome,
                    String apelido,
                    Long   codTipoOrgao,
                    String tipoOrgao,
                    String nomePublicacao,
                    String nomeResumido
            ) {}

            /** O objeto sempre vem; fora da Câmara (localExterno preenchido), todos os campos são null. */
            public record LocalCamaraRaw(
                    String nome,
                    String predio,
                    String sala,
                    String andar
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador do evento (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}"; }
        }

        public record ServerResponseRaw(
                EventoDetalheRaw dados,
                List<LinkRaw>    links
        ) implements ObjetoRaw<ServerResponseRaw.EventoDetalheRaw> {
            /**
             * uriDeputados, uriConvidados e fases vieram null em todas as respostas observadas
             * (usar Deputados para os participantes). urlDocumentoPauta aponta para /eventos/{id}/pauta.
             */
            public record EventoDetalheRaw(
                    Long                  id,
                    String                uri,
                    LocalDateTime         dataHoraInicio,
                    LocalDateTime         dataHoraFim,
                    String                situacao,
                    String                descricaoTipo,
                    String                descricao,
                    String                localExterno,
                    List<OrgaoRaw>        orgaos,
                    List<RequerimentoRaw> requerimentos,
                    LocalCamaraRaw        localCamara,
                    String                urlDocumentoPauta,
                    String                urlRegistro,
                    String                uriDeputados,
                    String                uriConvidados,
                    String                fases
            ) {}

            /** Requerimento que originou o evento (ex.: "REQ 27/2025 CME"); uri aponta para /proposicoes/{id}. */
            public record RequerimentoRaw(
                    String titulo,
                    String uri
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}/deputados
     *
     * Evento já ocorrido: deputados que registraram presença. Evento futuro: deputados que devem
     * participar (convidados ou membros dos órgãos responsáveis).
     */
    public static final class Deputados {

        private Deputados() {}

        /** @param id [obrigatório] Identificador do evento (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/deputados"; }
        }

        public record ServerResponseRaw(
                List<DeputadoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<DeputadoRaw> {
            /** Mesmo formato de DeputadosRaw.Listar.DeputadoRaw. Também usado em Pauta.relator. email, siglaPartido e uriPartido podem ser null. */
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

    /**
     * @api [METHOD :: GET] /eventos/{id}/orgaos
     *
     * Mesmo conteúdo do campo orgaos de BuscarPorId.
     */
    public static final class Orgaos {

        private Orgaos() {}

        /** @param id [obrigatório] Identificador do evento (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/orgaos"; }
        }

        public record ServerResponseRaw(
                List<OrgaoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<OrgaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /eventos/{id}/pauta
     *
     * Só eventos deliberativos têm pauta; nos demais, retorna lista vazia.
     */
    public static final class Pauta {

        private Pauta() {}

        /** @param id [obrigatório] Identificador do evento (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/pauta"; }
        }

        public record ServerResponseRaw(
                List<ItemPautaRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.ItemPautaRaw> {
            /**
             * Os nomes proposicao_ e proposicaoRelacionada_ (com underscore) são os mesmos do JSON da API.
             * relator, textoParecer, proposicaoRelacionada_, uriVotacao e situacaoItem podem ser null.
             * uriVotacao vem com barra no final (ex.: ".../votacoes/2344938-42/").
             */
            public record ItemPautaRaw(
                    Integer                  ordem,
                    String                   topico,
                    String                   regime,
                    Integer                  codRegime,
                    String                   titulo,
                    ProposicaoRaw            proposicao_,
                    DeputadoRaw              relator,
                    String                   textoParecer,
                    ProposicaoRelacionadaRaw proposicaoRelacionada_,
                    String                   uriVotacao,
                    String                   situacaoItem
            ) {}

            /** Mesmo formato de ProposicoesRaw.Listar.ProposicaoRaw. */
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

            /** Mesmo formato de ProposicoesRaw.Relacionadas: codTipo, numero e ano vêm como String. dataApresentacao costuma vir null. */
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
     * @api [METHOD :: GET] /eventos/{id}/votacoes
     *
     * Só eventos deliberativos têm votações; nos demais, retorna lista vazia.
     */
    public static final class Votacoes {

        private Votacoes() {}

        /** @param id [obrigatório] Identificador do evento (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/eventos/{id}/votacoes"; }
        }

        /** Itens reutilizam VotacaoRaw da frente Votações (mesmo schema "Votacao" na spec). */
        public record ServerResponseRaw(
                List<VotacaoRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<VotacaoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/eventos/codSituacaoEvento
     */
    public static final class CodSituacaoEvento {

        private CodSituacaoEvento() {}

        /** Endpoint sem parâmetros. Atenção: nome vem com espaços à direita (ex.: "Convocada                "). */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos/codSituacaoEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesEvento
     */
    public static final class SituacoesEvento {

        private SituacoesEvento() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/eventos/codSituacaoEvento. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/eventos/codTipoEvento
     */
    public static final class CodTipoEvento {

        private CodTipoEvento() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos/codTipoEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposEvento
     */
    public static final class TiposEvento {

        private TiposEvento() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/eventos/codTipoEvento. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposEvento"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
