package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api/deputados contra a base de teste (ver fixtures/base.sql e arquivos-camara/cotas/Ano-2024.csv). */
class DeputiesIntegrationTest extends IntegrationTest {

    @Test
    void listaOrdenadaPorNome() throws Exception {
        mvc.perform(get("/api/deputados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.itens[*].nome")
                        .value(contains("Ana Pereira", "Carlos Lima", "João Ação", "Maria Souza", "Pedro Alves")));
    }

    @Test
    void filtroPorNomeIgnoraAcentoEMaiusculas() throws Exception {
        mvc.perform(get("/api/deputados").param("nome", "JOAO acao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(10001))
                .andExpect(jsonPath("$.itens[0].partido").value("PAB"))
                .andExpect(jsonPath("$.itens[0].uf").value("SP"));
    }

    @Test
    void filtroPorPartidoUsaOPartidoAtual() throws Exception {
        // João Ação era do MDN até 2023: conta só no PAB.
        mvc.perform(get("/api/deputados").param("partido", "pab"))
                .andExpect(jsonPath("$.itens[*].id").value(contains(10001, 10002)));
        mvc.perform(get("/api/deputados").param("partido", "MDN"))
                .andExpect(jsonPath("$.itens[*].id").value(contains(10005)));
    }

    @Test
    void gastoMensalDoAnoMaisRecenteNaListagem() throws Exception {
        mvc.perform(get("/api/deputados").param("ordenarPor", "gasto"))
                .andExpect(jsonPath("$.itens[0].gastoMensal.ano").value(ANO))
                .andExpect(jsonPath("$.itens[0].gastoMensal.valores", hasSize(12)));
    }

    @Test
    void distribuicaoDasMetricasEmOrdemCrescente() throws Exception {
        mvc.perform(get("/api/deputados/distribuicao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gasto", hasSize(5)))
                .andExpect(jsonPath("$.gasto[4]").value(10300.40))
                .andExpect(jsonPath("$.presencaVotacoes").isArray());
        mvc.perform(get("/api/deputados/distribuicao").param("legislatura", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void ordenacaoPorMetricaEMetricasCalculadas() throws Exception {
        mvc.perform(get("/api/deputados").param("ordenarPor", "gasto"))
                .andExpect(jsonPath("$.itens[0].id").value(10001))
                .andExpect(jsonPath("$.itens[0].metricas.gasto").value(10300.40))
                .andExpect(jsonPath("$.itens[0].metricas.lancamentos").value(4))
                .andExpect(jsonPath("$.itens[0].metricas.presencaVotacoes.percentual").value(100.0))
                .andExpect(jsonPath("$.itens[0].metricas.fidelidadePartidaria.percentual").value(100.0));

        mvc.perform(get("/api/deputados").param("ordenarPor", "fidelidade").param("ordem", "asc"))
                // MDN liberou todas as votações: sem orientação Sim/Não, a fidelidade não existe e vai para o fim.
                .andExpect(jsonPath("$.itens[0].id").value(10002))
                .andExpect(jsonPath("$.itens[0].metricas.fidelidadePartidaria.percentual").value(80.0))
                .andExpect(jsonPath("$.itens[0].metricas.fidelidadePartidaria.parte").value(28))
                .andExpect(jsonPath("$.itens[0].metricas.fidelidadePartidaria.total").value(35))
                .andExpect(jsonPath("$.itens[4].id").value(10005))
                .andExpect(jsonPath("$.itens[4].metricas.fidelidadePartidaria.percentual").value(nullValue()));
    }

    @Test
    void perfilComMetricasEComparacao() throws Exception {
        mvc.perform(get("/api/deputados/10001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("João Ação"))
                .andExpect(jsonPath("$.legislatura").value(57))
                .andExpect(jsonPath("$.mandatoAtual.partido").value("PAB"))
                .andExpect(jsonPath("$.metricas.proposicoesApresentadas").value(1))
                .andExpect(jsonPath("$.metricas.presencaReunioes.percentual").value(100.0))
                .andExpect(jsonPath("$.comparacao.camara.gasto").value(524.90))
                .andExpect(jsonPath("$.frentes").value(1))
                .andExpect(jsonPath("$.comissoesAtuais").value(1));

        mvc.perform(get("/api/deputados/10005"))
                .andExpect(jsonPath("$.metricas.presencaVotacoes.parte").value(30))
                .andExpect(jsonPath("$.metricas.presencaVotacoes.total").value(35));
    }

    @Test
    void gastosMarcamLancamentoAcimaDoPadrao() throws Exception {
        mvc.perform(get("/api/deputados/10001/gastos").param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.totalLiquido").value(10300.40))
                .andExpect(jsonPath("$.resumo.lancamentos").value(4))
                .andExpect(jsonPath("$.resumo.medianaCamaraAnual").value(524.90))
                .andExpect(jsonPath("$.porCategoria", hasSize(2)))
                .andExpect(jsonPath("$.lancamentos.itens[?(@.acimaDoPadrao == true)].valorLiquido").value(contains(9800.0)));
    }

    @Test
    void gastosTrazemOs12MesesMesmoComFiltroDeMes() throws Exception {
        mvc.perform(get("/api/deputados/10001/gastos").param("ano", "2024").param("mes", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porMes", hasSize(12)))
                .andExpect(jsonPath("$.porMes[0].mes").value(1))
                .andExpect(jsonPath("$.porMes[11].mes").value(12));
    }

    @Test
    void votosComDivergenciaDoPartido() throws Exception {
        mvc.perform(get("/api/deputados/10002/votacoes").param("ano", "2024").param("itens", "50"))
                .andExpect(jsonPath("$.total").value(35));

        mvc.perform(get("/api/deputados/10002/votacoes").param("divergencias", "true").param("itens", "50"))
                .andExpect(jsonPath("$.total").value(7))
                .andExpect(jsonPath("$.itens[*].voto").value(everyItem(is("Não"))))
                .andExpect(jsonPath("$.itens[*].orientacaoPartido").value(everyItem(is("Sim"))))
                .andExpect(jsonPath("$.itens[*].orientacaoGoverno").value(everyItem(is("Sim"))))
                .andExpect(jsonPath("$.itens[*].divergiuDoPartido").value(everyItem(is(true))));
    }

    @Test
    void proposicoesDeAutoria() throws Exception {
        mvc.perform(get("/api/deputados/10001/proposicoes"))
                .andExpect(jsonPath("$.itens[*].titulo").value(contains("REQ 300/2024", "PL 100/2024")));
        mvc.perform(get("/api/deputados/10001/proposicoes").param("tipo", "pl"))
                .andExpect(jsonPath("$.itens[*].titulo").value(contains("PL 100/2024")));
    }

    @Test
    void atuacaoETrajetoria() throws Exception {
        mvc.perform(get("/api/deputados/10001/atuacao"))
                .andExpect(jsonPath("$.orgaos[0].orgao.sigla").value("CEDU"))
                .andExpect(jsonPath("$.orgaos[0].cargo").value("Presidente"))
                .andExpect(jsonPath("$.frentes[0].frente.id").value(80001))
                .andExpect(jsonPath("$.frentes[0].cargo").value("Coordenador"));

        mvc.perform(get("/api/deputados/10002/atuacao"))
                .andExpect(jsonPath("$.relatorias").value(1));

        mvc.perform(get("/api/deputados/10001/trajetoria"))
                .andExpect(jsonPath("$[*].partido").value(contains("MDN", "MDN", "PAB")))
                .andExpect(jsonPath("$[0].legislatura").value(56));
    }

    @Test
    void semelhantesPorConcordanciaDeVoto() throws Exception {
        mvc.perform(get("/api/deputados/10001/semelhantes").param("limite", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].deputado.id").value(contains(10002, 10005)))
                .andExpect(jsonPath("$[0].concordancia").value(80.0))
                .andExpect(jsonPath("$[0].votacoesEmComum").value(35))
                .andExpect(jsonPath("$[1].concordancia").value(40.0))
                .andExpect(jsonPath("$[1].votacoesEmComum").value(30));
    }

    @Test
    void comparacaoEntreDeputados() throws Exception {
        mvc.perform(get("/api/deputados/comparar").param("ids", "10001", "10003"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deputados", hasSize(2)))
                .andExpect(jsonPath("$.concordancia[0].concordancia").value(0.0))
                .andExpect(jsonPath("$.concordancia[0].votacoesEmComum").value(35));
    }

    @Test
    void deputadoInexistenteDa404() throws Exception {
        mvc.perform(get("/api/deputados/99999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.recurso").value("deputado"))
                .andExpect(jsonPath("$.id").value(99999));
    }

    @Test
    void parametrosInvalidosDao400ComOCampo() throws Exception {
        mvc.perform(get("/api/deputados").param("itens", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("itens"));

        mvc.perform(get("/api/deputados/10001/gastos").param("ano", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("ano"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("tipo inválido"));

        mvc.perform(get("/api/deputados/comparar").param("ids", "10001"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("ids"));
    }
}
