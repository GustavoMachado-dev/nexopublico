package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ReferenciaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.util.List;

/**
 * "Raw" DTOs for the REFERENCES section of the Chamber's Open Data API.
 * Each endpoint has its own nested class containing:
 *   - ClientRequestRaw  -> no parameters (all /referencias endpoints are fixed)
 *   - ServerResponseRaw -> exact mirror of the JSON returned by the Chamber
 *
 * Only the endpoints the spec lists solely under the Referências section live here. The other /referencias
 * are in the sections where the spec groups them: DeputadosRaw, ProposicoesRaw, EventosRaw and OrgaosRaw.
 *
 * Two response formats:
 *   - Simple lists: "dados" is a list of ReferenciaRaw (cod, sigla, nome, descricao).
 *   - Aggregates (/referencias/deputados, /eventos, /orgaos, /proposicoes): "dados" is an object with
 *     one ReferenciaRaw list per parameter of the corresponding endpoint.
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

        /** Endpoint without parameters. */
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

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/eventos"; }
        }

        public record ServerResponseRaw(
                ReferenciasEventoRaw dados,
                List<LinkRaw>        links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasEventoRaw> {
            /** nome in codSituacao comes with trailing spaces. */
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

        /** Endpoint without parameters. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/orgaos"; }
        }

        public record ServerResponseRaw(
                ReferenciasOrgaoRaw dados,
                List<LinkRaw>       links
        ) implements ObjetoRaw<ServerResponseRaw.ReferenciasOrgaoRaw> {
            /** Note: here the keys are idTipoOrgao/idSituacao, not codTipoOrgao/codSituacao. */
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

        /** Endpoint without parameters. */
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

        /** Endpoint without parameters. Profession titles in the masculine form; cod matches codTipoProfissao. */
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

        /** Endpoint without parameters. sigla = UF (e.g. "AC"), nome in upper case (e.g. "ACRE"). */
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

        /** Endpoint without parameters. Returns the same content as /referencias/deputados/siglaUF. */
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

        /** Endpoint without parameters. Expense types of the CEAP allowance (nome in upper case). */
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

        /** Endpoint without parameters. */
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

        /** Endpoint without parameters. Returns the same content as /referencias/orgaos/codTipoOrgao. */
        public record ClientRequestRaw() implements RequestRaw {
            @Override public String path() { return "/referencias/tiposOrgao"; }
        }

        public record ServerResponseRaw(
                List<ReferenciaRaw> dados,
                List<LinkRaw>       links
        ) implements ListaRaw<ReferenciaRaw> {}
    }
}
