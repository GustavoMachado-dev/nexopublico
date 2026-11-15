package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.Ordem;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw.Listar.ServerResponseRaw.EventoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.FrentesRaw.Listar.ServerResponseRaw.FrenteRaw;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE DEPUTADOS na API de Dados Abertos da Câmara.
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
 * Além de /deputados/**, inclui os endpoints que a spec agrupa na seção Deputados:
 * /legislaturas/{id}/mesa e /referencias de situação de deputado.
 * /legislaturas/{id}/lideres, também listado em Deputados, fica em LideresRaw.PorLegislatura.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class DeputadosRaw {

    private DeputadosRaw() {}

    /**
     * @api [METHOD :: GET] /deputados
     */
    public static final class Listar {
        private Listar() {}
        public enum OrdenarPor { id, idLegislatura, nome, siglaUF, siglaPartido }

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param id            [opcional] Um ou mais ids de deputado.
         * @param nome          [opcional] Parte do nome parlamentar.
         * @param idLegislatura [opcional] Uma ou mais legislaturas.
         * @param siglaUf       [opcional] Uma ou mais siglas de UF.
         * @param siglaPartido  [opcional] Uma ou mais siglas de partido.
         * @param siglaSexo     [opcional] "M" ou "F".
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param dataInicio    [opcional] Início do intervalo.
         * @param dataFim       [opcional] Fim do intervalo.
         * @param ordem         [opcional] Padrão da API: ASC.
         * @param ordenarPor    [opcional] Padrão da API: nome.
         */
        public record ClientRequestRaw(
                List<Long>    id,
                String        nome,
                List<Integer> idLegislatura,
                List<String>  siglaUf,
                List<String>  siglaPartido,
                String        siglaSexo,
                Integer       pagina,
                Integer       itens,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Ordem         ordem,
                OrdenarPor    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/deputados"; }
        }

        public record ServerResponseRaw(
                List<DeputadoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<ServerResponseRaw.DeputadoRaw> {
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
     * @api [METHOD :: GET] /deputados/{id}
     */

    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}"; }
        }

        public record ServerResponseRaw(
                DeputadoDetalheRaw dados,
                List<LinkRaw>      links
        ) implements ObjetoRaw<ServerResponseRaw.DeputadoDetalheRaw> {
            /** dataFalecimento e urlWebsite podem ser null. */
            public record DeputadoDetalheRaw(
                    Long            id,
                    String          uri,
                    String          nomeCivil,
                    UltimoStatusRaw ultimoStatus,
                    String          cpf,
                    String          sexo,
                    String          urlWebsite,
                    List<String>    redeSocial,
                    LocalDate       dataNascimento,
                    LocalDate       dataFalecimento,
                    String          ufNascimento,
                    String          municipioNascimento,
                    String          escolaridade
            ) {}

            /** Atenção: aqui uriPartido e email costumam vir null; o e-mail real está em gabinete.email. */
            public record UltimoStatusRaw(
                    Long        id,
                    String      uri,
                    String      nome,
                    String      siglaPartido,
                    String      uriPartido,
                    String      siglaUf,
                    Integer     idLegislatura,
                    String      urlFoto,
                    String      email,
                    LocalDate   data,
                    String      nomeEleitoral,
                    GabineteRaw gabinete,
                    String      situacao,
                    String      condicaoEleitoral,
                    String      descricaoStatus
            ) {}

            public record GabineteRaw(
                    String nome,
                    String predio,
                    String sala,
                    String andar,
                    String telefone,
                    String email
            ) {}
        }
    }

   /**
    * @api [METHOD :: GET] /deputados/{id}/despesas
    */

    public static final class Despesas {

        private Despesas() {}

        /**
         * @param id                [obrigatório] Identificador do deputado (path param).
         * @param idLegislatura     [opcional] Uma ou mais legislaturas em que ocorreram as despesas.
         * @param ano               [opcional] Um ou mais anos de ocorrência.
         * @param mes               [opcional] Um ou mais meses de ocorrência (1 a 12).
         * @param cnpjCpfFornecedor [opcional] CNPJ ou CPF do fornecedor, apenas números.
         * @param pagina            [opcional] Número da página, a partir de 1.
         * @param itens             [opcional] Quantidade máxima de itens por página.
         * @param ordem             [opcional] Padrão da API: ASC.
         * @param ordenarPor        [opcional] Qualquer campo do retorno ou idLegislatura. Padrão da API: ano.
         */
        public record ClientRequestRaw(
                Long          id,
                List<Integer> idLegislatura,
                List<Integer> ano,
                List<Integer> mes,
                String        cnpjCpfFornecedor,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                String        ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/despesas"; }
        }

        public record ServerResponseRaw(
                List<DespesaRaw> dados,
                List<LinkRaw>    links
        ) implements ListaRaw<ServerResponseRaw.DespesaRaw> {
            /** dataDocumento mantida como String: o formato não pôde ser confirmado em resposta real. */
            public record DespesaRaw(
                    Integer ano,
                    Integer mes,
                    String  tipoDespesa,
                    String  codDocumento,
                    String  tipoDocumento,
                    Long    codTipoDocumento,
                    String  dataDocumento,
                    String  numDocumento,
                    Double  valorDocumento,
                    String  urlDocumento,
                    String  nomeFornecedor,
                    String  cnpjCpfFornecedor,
                    Double  valorLiquido,
                    Double  valorGlosa,
                    String  numRessarcimento,
                    Long    codLote,
                    Integer parcela
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/discursos
     */
    public static final class Discursos {

        private Discursos() {}

        /**
         * @param id            [obrigatório] Identificador do deputado (path param).
         * @param idLegislatura [opcional] Uma ou mais legislaturas.
         * @param dataInicio    [opcional] Início do intervalo.
         * @param dataFim       [opcional] Fim do intervalo.
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         * @param ordem         [opcional] Padrão da API: DESC.
         * @param ordenarPor    [opcional] Campo do retorno. Padrão da API: dataHoraInicio.
         */
        public record ClientRequestRaw(
                Long          id,
                List<Integer> idLegislatura,
                LocalDate     dataInicio,
                LocalDate     dataFim,
                Integer       pagina,
                Integer       itens,
                Ordem         ordem,
                String        ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/discursos"; }
        }

        public record ServerResponseRaw(
                List<DiscursoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<ServerResponseRaw.DiscursoRaw> {
            /** sumario pode conter entidades HTML (ex.: &nbsp;). */
            public record DiscursoRaw(
                    LocalDateTime dataHoraInicio,
                    LocalDateTime dataHoraFim,
                    String        uriEvento,
                    FaseEventoRaw faseEvento,
                    String        tipoDiscurso,
                    String        urlTexto,
                    String        urlAudio,
                    String        urlVideo,
                    String        keywords,
                    String        sumario,
                    String        transcricao
            ) {}

            public record FaseEventoRaw(
                    String        titulo,
                    LocalDateTime dataHoraInicio,
                    LocalDateTime dataHoraFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/eventos
     */
    public static final class Eventos {

        private Eventos() {}

        /**
         * @param id         [obrigatório] Identificador do deputado (path param).
         * @param dataInicio [opcional] Início do intervalo.
         * @param dataFim    [opcional] Fim do intervalo.
         * @param pagina     [opcional] Número da página, a partir de 1.
         * @param itens      [opcional] Quantidade máxima de itens por página.
         * @param ordem      [opcional] Padrão da API: ASC.
         * @param ordenarPor [opcional] Campo do retorno. Padrão da API: dataHoraInicio.
         */
        public record ClientRequestRaw(
                Long      id,
                LocalDate dataInicio,
                LocalDate dataFim,
                Integer   pagina,
                Integer   itens,
                Ordem     ordem,
                String    ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/eventos"; }
        }

        /** Itens reutilizam EventoRaw da frente Eventos (mesmo formato de /eventos). */
        public record ServerResponseRaw(
                List<EventoRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<EventoRaw> {}
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/frentes
     */
    public static final class Frentes {

        private Frentes() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/frentes"; }
        }

        /** Itens reutilizam FrenteRaw da frente Frentes (mesmo schema "Frente" na spec). */
        public record ServerResponseRaw(
                List<FrenteRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<FrenteRaw> {}
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/historico
     */
    public static final class Historico {

        private Historico() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/historico"; }
        }

        public record ServerResponseRaw(
                List<HistoricoRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.HistoricoRaw> {
            public record HistoricoRaw(
                    Long          id,
                    String        uri,
                    String        nome,
                    String        nomeEleitoral,
                    String        siglaPartido,
                    String        uriPartido,
                    String        siglaUf,
                    Integer       idLegislatura,
                    String        email,
                    String        urlFoto,
                    LocalDateTime dataHora,
                    String        situacao,
                    String        condicaoEleitoral,
                    String        descricaoStatus
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/historico-old
     *
     * Versão antiga de /deputados/{id}/historico, mantida pela API. Mesmos campos; a diferença
     * observada é que aqui dataHora vem com hora zerada (ex.: "2019-02-01T00:00" vs "2019-02-01T11:45").
     */
    public static final class HistoricoOld {

        private HistoricoOld() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/historico-old"; }
        }

        /** Itens reutilizam Historico.ServerResponseRaw.HistoricoRaw (mesmo schema na spec). */
        public record ServerResponseRaw(
                List<Historico.ServerResponseRaw.HistoricoRaw> dados,
                List<LinkRaw>                                  links
        ) implements ListaRaw<Historico.ServerResponseRaw.HistoricoRaw> {}
    }

    // =====================================================================
    // GET /deputados/{id}/mandatosExternos
    // =====================================================================

    /**
     * @api [METHOD :: GET] /deputados/{id}/mandatosExternos
     */
    public static final class MandatosExternos {

        private MandatosExternos() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/mandatosExternos"; }
        }

        public record ServerResponseRaw(
                List<MandatoExternoRaw> dados,
                List<LinkRaw>           links
        ) implements ListaRaw<ServerResponseRaw.MandatoExternoRaw> {
            /** anoInicio e anoFim vêm como String (ex.: "2009"). */
            public record MandatoExternoRaw(
                    String cargo,
                    String siglaUf,
                    String municipio,
                    String anoInicio,
                    String anoFim,
                    String siglaPartidoEleicao,
                    String uriPartidoEleicao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/ocupacoes
     */
    public static final class Ocupacoes {

        private Ocupacoes() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/ocupacoes"; }
        }

        public record ServerResponseRaw(
                List<OcupacaoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<ServerResponseRaw.OcupacaoRaw> {
            /** Sem dados cadastrados, a API retorna um item com todos os campos null. */
            public record OcupacaoRaw(
                    String  titulo,
                    String  entidade,
                    String  entidadeUF,
                    String  entidadePais,
                    Integer anoInicio,
                    Integer anoFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/orgaos
     */
    public static final class Orgaos {

        private Orgaos() {}

        public enum OrdenarPor { idOrgao, siglaOrgao, nomeOrgao, titulo, dataInicio, dataFim }

        /**
         * @param id         [obrigatório] Identificador do deputado (path param).
         * @param dataInicio [opcional] Início do intervalo.
         * @param dataFim    [opcional] Fim do intervalo.
         * @param pagina     [opcional] Número da página, a partir de 1.
         * @param itens      [opcional] Quantidade máxima de itens por página.
         * @param ordem      [opcional] Padrão da API: ASC.
         * @param ordenarPor [opcional] Padrão da API: dataInicio.
         */
        public record ClientRequestRaw(
                Long       id,
                LocalDate  dataInicio,
                LocalDate  dataFim,
                Integer    pagina,
                Integer    itens,
                Ordem      ordem,
                OrdenarPor ordenarPor
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/orgaos"; }
        }

        public record ServerResponseRaw(
                List<OrgaoRaw> dados,
                List<LinkRaw>  links
        ) implements ListaRaw<ServerResponseRaw.OrgaoRaw> {
            /** dataFim null indica participação ainda ativa. */
            public record OrgaoRaw(
                    Long          idOrgao,
                    String        uriOrgao,
                    String        siglaOrgao,
                    String        nomeOrgao,
                    String        nomePublicacao,
                    String        titulo,
                    String        codTitulo,
                    LocalDateTime dataInicio,
                    LocalDateTime dataFim
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /deputados/{id}/profissoes
     */
    public static final class Profissoes {

        private Profissoes() {}

        /** @param id [obrigatório] Identificador do deputado (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/profissoes"; }
        }

        public record ServerResponseRaw(
                List<ProfissaoRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.ProfissaoRaw> {
            /** Sem dados cadastrados, a API retorna um item com todos os campos null. */
            public record ProfissaoRaw(
                    LocalDateTime dataHora,
                    Long          codTipoProfissao,
                    String        titulo
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /legislaturas/{id}/mesa
     */
    public static final class Mesa {

        private Mesa() {}

        /**
         * @param id         [obrigatório] Número da legislatura (path param).
         * @param dataInicio [opcional] Início do intervalo da composição da Mesa.
         * @param dataFim    [opcional] Fim do intervalo da composição da Mesa.
         */
        public record ClientRequestRaw(
                Integer   id,
                LocalDate dataInicio,
                LocalDate dataFim
        ) implements RequestRaw {
            @Override public String path() { return "/legislaturas/{id}/mesa"; }
        }

        public record ServerResponseRaw(
                List<MembroMesaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ServerResponseRaw.MembroMesaRaw> {
            /** email costuma vir null. dataFim null indica cargo ainda ativo. codTitulo vem como String (ex.: "3"). */
            public record MembroMesaRaw(
                    Long      id,
                    String    uri,
                    String    nome,
                    String    siglaPartido,
                    String    uriPartido,
                    String    siglaUf,
                    Integer   idLegislatura,
                    String    urlFoto,
                    String    email,
                    LocalDate dataInicio,
                    LocalDate dataFim,
                    String    titulo,
                    String    codTitulo
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /referencias/deputados/codSituacao
     */
    public static final class CodSituacao {

        private CodSituacao() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/deputados/codSituacao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/situacoesDeputado
     */
    public static final class SituacoesDeputado {

        private SituacoesDeputado() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/deputados/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesDeputado"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
