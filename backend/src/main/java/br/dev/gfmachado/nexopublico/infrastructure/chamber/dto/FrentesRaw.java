package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.LinkRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ListaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.ObjetoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;

import java.util.List;

/**
 * DTOs "Raw" da FRENTE DE FRENTES PARLAMENTARES na API de Dados Abertos da Câmara.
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
 * FrenteRaw (em Listar) também é usado por DeputadosRaw.Frentes.
 *
 * Spec: https://dadosabertos.camara.leg.br/swagger/api.html
 */
public final class FrentesRaw {

    private FrentesRaw() {}

    /**
     * @api [METHOD :: GET] /frentes
     *
     * Sem idLegislatura, a API retorna todas as frentes criadas desde 2003.
     */
    public static final class Listar {
        private Listar() {}

        /**
         * Todos os campos são query params e opcionais.
         *
         * @param idLegislatura [opcional] Uma ou mais legislaturas.
         * @param pagina        [opcional] Número da página, a partir de 1.
         * @param itens         [opcional] Quantidade máxima de itens por página.
         */
        public record ClientRequestRaw(
                List<Integer> idLegislatura,
                Integer       pagina,
                Integer       itens
        ) implements RequestRaw {
            @Override public String path() { return "/frentes"; }
        }

        public record ServerResponseRaw(
                List<FrenteRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.FrenteRaw> {
            public record FrenteRaw(
                    Long    id,
                    String  uri,
                    String  titulo,
                    Integer idLegislatura
            ) {}
        }
    }

    /**
     * @api [METHOD :: GET] /frentes/{id}
     */
    public static final class BuscarPorId {

        private BuscarPorId() {}

        /** @param id [obrigatório] Identificador da frente (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/frentes/{id}"; }
        }

        public record ServerResponseRaw(
                FrenteDetalheRaw dados,
                List<LinkRaw>    links
        ) implements ObjetoRaw<ServerResponseRaw.FrenteDetalheRaw> {
            /**
             * situacao é texto livre (ex.: "04/05/2023 - Recebido o REQ 1397/2023, ..."), não um código.
             * keywords, idSituacao e urlWebsite vieram null em todas as respostas observadas.
             */
            public record FrenteDetalheRaw(
                    Long           id,
                    String         uri,
                    String         titulo,
                    Integer        idLegislatura,
                    String         telefone,
                    String         email,
                    String         keywords,
                    Integer        idSituacao,
                    String         situacao,
                    String         urlWebsite,
                    String         urlDocumento,
                    CoordenadorRaw coordenador
            ) {}

            /**
             * Mesmo formato de DeputadosRaw.Listar.DeputadoRaw. Em frentes antigas pode vir só o nome,
             * com os demais campos null.
             */
            public record CoordenadorRaw(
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
     * @api [METHOD :: GET] /frentes/{id}/membros
     *
     * Em frentes mistas, só os deputados são listados (senadores não aparecem).
     */
    public static final class Membros {

        private Membros() {}

        /** @param id [obrigatório] Identificador da frente (path param). */
        public record ClientRequestRaw(
                Long id
        ) implements RequestRaw {
            @Override public String path() { return "/frentes/{id}/membros"; }
        }

        public record ServerResponseRaw(
                List<MembroRaw> dados,
                List<LinkRaw>   links
        ) implements ListaRaw<ServerResponseRaw.MembroRaw> {
            /**
             * titulo/codTitulo: ex. "Coordenador" (14), "Membro" (1004).
             * dataInicio e dataFim mantidas como String: vieram null em todas as respostas, formato não confirmado.
             */
            public record MembroRaw(
                    Long    id,
                    String  uri,
                    String  nome,
                    String  siglaPartido,
                    String  uriPartido,
                    String  siglaUf,
                    Integer idLegislatura,
                    String  urlFoto,
                    String  email,
                    String  titulo,
                    Integer codTitulo,
                    String  dataInicio,
                    String  dataFim
            ) {}
        }
    }
}
