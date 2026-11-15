package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE REFERÊNCIAS na API de Dados Abertos da Câmara.
 * Cada endpoint tem sua própria classe aninhada contendo:
 *   - ClientRequestRaw  -> sem parâmetros (todos os endpoints /referencias são fixos)
 *   - ServerResponseRaw -> espelho exato do JSON retornado pela Câmara
 *
 * Aqui ficam só os endpoints que a spec lista apenas na seção Referências. Os demais /referencias
 * estão nas frentes em que a spec os agrupa: DeputadosRaw, ProposicoesRaw, EventosRaw e OrgaosRaw.
 *
 * Dois formatos de resposta:
 *   - Listas simples: "dados" é uma lista de ReferenciaRaw (cod, sigla, nome, descricao).
 *   - Agregados (/referencias/deputados, /eventos, /orgaos, /proposicoes): "dados" é um objeto com
 *     uma lista de ReferenciaRaw por parâmetro do endpoint correspondente.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class ReferenciasRaw {

    private ReferenciasRaw() {}

    /**
     * @api [METHOD :: GET] /referencias/deputados
     */
    public static final class Deputados {

        private Deputados() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/deputados"; }
        }

        public record ServerResponseRaw(
                ReferenciasDeputadoRaw dados,
                List<LinkRaw>          links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasDeputadoRaw> {
            public record ReferenciasDeputadoRaw(
                    List<ReferenciaRaw> siglaUF,
                    List<ReferenciaRaw> siglaSituacao,
                    List<ReferenciaRaw> codTipoProfissao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /referencias/eventos
     */
    public static final class Eventos {

        private Eventos() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos"; }
        }

        public record ServerResponseRaw(
                ReferenciasEventoRaw dados,
                List<LinkRaw>        links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasEventoRaw> {
            /** nome de codSituacao vem com espaços à direita. */
            public record ReferenciasEventoRaw(
                    List<ReferenciaRaw> codTipoEvento,
                    List<ReferenciaRaw> codSituacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /referencias/orgaos
     */
    public static final class Orgaos {

        private Orgaos() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/orgaos"; }
        }

        public record ServerResponseRaw(
                ReferenciasOrgaoRaw dados,
                List<LinkRaw>       links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasOrgaoRaw> {
            /** Atenção: aqui as chaves são idTipoOrgao/idSituacao, e não codTipoOrgao/codSituacao. */
            public record ReferenciasOrgaoRaw(
                    List<ReferenciaRaw> idTipoOrgao,
                    List<ReferenciaRaw> idSituacao
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /referencias/proposicoes
     */
    public static final class Proposicoes {

        private Proposicoes() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/proposicoes"; }
        }

        public record ServerResponseRaw(
                ReferenciasProposicaoRaw dados,
                List<LinkRaw>            links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasProposicaoRaw> {
            public record ReferenciasProposicaoRaw(
                    List<ReferenciaRaw> siglaTipo,
                    List<ReferenciaRaw> codSituacao,
                    List<ReferenciaRaw> tiposTramitacao,
                    List<ReferenciaRaw> codTema,
                    List<ReferenciaRaw> codTipoAutor
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /referencias/deputados/codTipoProfissao
     */
    public static final class CodTipoProfissao {

        private CodTipoProfissao() {}

        /** Endpoint sem parâmetros. Títulos de profissão no masculino; cod corresponde a codTipoProfissao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/deputados/codTipoProfissao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/deputados/siglaUF
     */
    public static final class SiglaUF {

        private SiglaUF() {}

        /** Endpoint sem parâmetros. sigla = UF (ex.: "AC"), nome em maiúsculas (ex.: "ACRE"). */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/deputados/siglaUF"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/uf
     */
    public static final class Uf {

        private Uf() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/deputados/siglaUF. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/uf"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/deputados/tipoDespesa
     */
    public static final class TipoDespesa {

        private TipoDespesa() {}

        /** Endpoint sem parâmetros. Tipos de despesa da Cota Parlamentar (nome em maiúsculas). */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/deputados/tipoDespesa"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/orgaos/codTipoOrgao
     */
    public static final class CodTipoOrgao {

        private CodTipoOrgao() {}

        /** Endpoint sem parâmetros. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/orgaos/codTipoOrgao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }

    /**
     * @api [METHOD :: GET] /referencias/tiposOrgao
     */
    public static final class TiposOrgao {

        private TiposOrgao() {}

        /** Endpoint sem parâmetros. Retorna o mesmo conteúdo de /referencias/orgaos/codTipoOrgao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposOrgao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
