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
 * "Raw" DTOs for the DEPUTIES section of the Chamber's Open Data API.
 * Each endpoint has its own nested class containing:
 *   - ClientRequestRaw  -> parameters sent to the Chamber (field names match the API's)
 *   - ServerResponseRaw -> exact mirror of the JSON returned by the Chamber
 *
 * The URI of any ClientRequestRaw is built by ChamberQueryBuilder.
 *
 * Required vs. optional (per the spec):
 *   - [required] path params ({id}); null throws IllegalArgumentException in ChamberQueryBuilder.
 *   - [optional] all query params; null (or an empty list) is omitted from the URI and the API applies its default.
 *
 * Besides /deputados/**, includes the endpoints the spec groups under the Deputados section:
 * /legislaturas/{id}/mesa and the deputy-status /referencias.
 * /legislaturas/{id}/lideres, also listed under Deputados, lives in LideresRaw.PorLegislatura.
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
         * All fields are optional query params.
         *
         * @param id            [optional] One or more deputy ids.
         * @param nome          [optional] Part of the parliamentary name.
         * @param idLegislatura [optional] One or more legislative terms.
         * @param siglaUf       [optional] One or more state (UF) acronyms.
         * @param siglaPartido  [optional] One or more party acronyms.
         * @param siglaSexo     [optional] "M" or "F".
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         * @param dataInicio    [optional] Start of the range.
         * @param dataFim       [optional] End of the range.
         * @param ordem         [optional] API default: ASC.
         * @param ordenarPor    [optional] API default: nome.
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

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}"; }
        }

        public record ServerResponseRaw(
                DeputadoDetalheRaw dados,
                List<LinkRaw>      links
        ) implements ObjetoRaw<ServerResponseRaw.DeputadoDetalheRaw> {
            /** dataFalecimento and urlWebsite may be null. */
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

            /** Note: here uriPartido and email are usually null; the actual e-mail is in gabinete.email. */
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
         * @param id                [required] Deputy identifier (path param).
         * @param idLegislatura     [optional] One or more legislative terms in which the expenses occurred.
         * @param ano               [optional] One or more years of occurrence.
         * @param mes               [optional] One or more months of occurrence (1 to 12).
         * @param cnpjCpfFornecedor [optional] Supplier's CNPJ or CPF, digits only.
         * @param pagina            [optional] Page number, starting at 1.
         * @param itens             [optional] Maximum number of items per page.
         * @param ordem             [optional] API default: ASC.
         * @param ordenarPor        [optional] Any response field or idLegislatura. API default: ano.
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
            /** dataDocumento kept as String: its format could not be confirmed in a real response. */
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
         * @param id            [required] Deputy identifier (path param).
         * @param idLegislatura [optional] One or more legislative terms.
         * @param dataInicio    [optional] Start of the range.
         * @param dataFim       [optional] End of the range.
         * @param pagina        [optional] Page number, starting at 1.
         * @param itens         [optional] Maximum number of items per page.
         * @param ordem         [optional] API default: DESC.
         * @param ordenarPor    [optional] Response field. API default: dataHoraInicio.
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
            /** sumario may contain HTML entities (e.g. &nbsp;). */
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
         * @param id         [required] Deputy identifier (path param).
         * @param dataInicio [optional] Start of the range.
         * @param dataFim    [optional] End of the range.
         * @param pagina     [optional] Page number, starting at 1.
         * @param itens      [optional] Maximum number of items per page.
         * @param ordem      [optional] API default: ASC.
         * @param ordenarPor [optional] Response field. API default: dataHoraInicio.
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

        /** Items reuse EventoRaw from EventosRaw (same format as /eventos). */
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

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/frentes"; }
        }

        /** Items reuse FrenteRaw from FrentesRaw (same "Frente" schema in the spec). */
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

        /** @param id [required] Deputy identifier (path param). */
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
     * Old version of /deputados/{id}/historico, still kept by the API. Same fields; the observed difference
     * is that here dataHora comes with a zeroed time (e.g. "2019-02-01T00:00" vs "2019-02-01T11:45").
     */
    public static final class HistoricoOld {

        private HistoricoOld() {}

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/historico-old"; }
        }

        /** Items reuse Historico.ServerResponseRaw.HistoricoRaw (same schema in the spec). */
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

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/mandatosExternos"; }
        }

        public record ServerResponseRaw(
                List<MandatoExternoRaw> dados,
                List<LinkRaw>           links
        ) implements ListaRaw<ServerResponseRaw.MandatoExternoRaw> {
            /** anoInicio and anoFim come as String (e.g. "2009"). */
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

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/ocupacoes"; }
        }

        public record ServerResponseRaw(
                List<OcupacaoRaw> dados,
                List<LinkRaw>     links
        ) implements ListaRaw<ServerResponseRaw.OcupacaoRaw> {
            /** With no data on record, the API returns a single item with all fields null. */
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
         * @param id         [required] Deputy identifier (path param).
         * @param dataInicio [optional] Start of the range.
         * @param dataFim    [optional] End of the range.
         * @param pagina     [optional] Page number, starting at 1.
         * @param itens      [optional] Maximum number of items per page.
         * @param ordem      [optional] API default: ASC.
         * @param ordenarPor [optional] API default: dataInicio.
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
            /** A null dataFim means the membership is still active. */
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

        /** @param id [required] Deputy identifier (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/deputados/{id}/profissoes"; }
        }

        public record ServerResponseRaw(
                List<ProfissaoRaw> dados,
                List<LinkRaw>      links
        ) implements ListaRaw<ServerResponseRaw.ProfissaoRaw> {
            /** With no data on record, the API returns a single item with all fields null. */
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
         * @param id         [required] Legislative term number (path param).
         * @param dataInicio [optional] Start of the Board (Mesa) composition range.
         * @param dataFim    [optional] End of the Board (Mesa) composition range.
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
            /**
             * email is usually null. A null dataFim means the position is still held.
             * codTitulo comes as String (e.g. "3").
             */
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

        /** Endpoint without parameters. */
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

        /** Endpoint without parameters. Returns the same content as /referencias/deputados/codSituacao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/situacoesDeputado"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
