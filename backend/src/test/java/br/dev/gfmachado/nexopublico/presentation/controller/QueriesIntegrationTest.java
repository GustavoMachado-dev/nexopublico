package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Public queries beyond deputies, against the test dataset. One QueriesApi interface per test. */
class QueriesIntegrationTest extends IntegrationTest {

    @Test
    void spendingOverview() throws Exception {
        mvc.perform(get("/api/gastos").param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(12205.79))
                .andExpect(jsonPath("$.lancamentos").value(15))
                .andExpect(jsonPath("$.deputados").value(5))
                .andExpect(jsonPath("$.porCategoria", hasSize(2)))
                .andExpect(jsonPath("$.maioresDeputados[0].deputado.id").value(10001))
                .andExpect(jsonPath("$.porPartido[*].partido").value(hasItem("PAB")))
                // Every deputy with spending (the ranking is just the top ones) and the total per state.
                .andExpect(jsonPath("$.porDeputado", hasSize(5)))
                .andExpect(jsonPath("$.porDeputado[0].deputado.id").value(10001))
                .andExpect(jsonPath("$.porUf[*].uf").value(hasItem("SP")))
                .andExpect(jsonPath("$.porUf[?(@.uf == 'SP')].mediaPorDeputado").exists());
    }

    @Test
    void suppliersAndDetail() throws Exception {
        mvc.perform(get("/api/fornecedores").param("ano", "2024"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.itens[0].nome").value("Auto Posto Exemplo Ltda"))
                .andExpect(jsonPath("$.itens[0].total").value(11710.40))
                .andExpect(jsonPath("$.itens[0].deputados").value(5));

        mvc.perform(get("/api/fornecedores").param("ano", "2024").param("busca", "22222"))
                .andExpect(jsonPath("$.itens[*].nome").value(contains("Telefonia Exemplo S.A.")));

        int id = jdbc.sql("SELECT id FROM core.fornecedor WHERE cnpj_cpf = '11111111000111'").query(Integer.class).single();
        mvc.perform(get("/api/fornecedores/{id}", id).param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cnpjCpf").value("11111111000111"))
                .andExpect(jsonPath("$.porDeputado", hasSize(5)));
    }

    @Test
    void periodVotingEvents() throws Exception {
        mvc.perform(get("/api/votacoes").param("dataInicio", "2024-01-01").param("dataFim", "2024-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(36));
        mvc.perform(get("/api/votacoes").param("dataInicio", "2024-01-01").param("dataFim", "2024-12-31")
                        .param("orgao", "cedu"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].nominal").value(false));
        mvc.perform(get("/api/votacoes").param("dataInicio", "2024-01-01").param("dataFim", "2024-12-31")
                        .param("proposicao", "50002"))
                .andExpect(jsonPath("$.itens[*].id").value(contains("50001-2")));
    }

    @Test
    void votingResultInFilterAndResponse() throws Exception {
        // Each response item's outcome is the same one the filter uses (rule in Java and in SQL).
        for (String result : new String[] {"aprovada", "rejeitada", "texto-mantido", "texto-suprimido"}) {
            mvc.perform(get("/api/votacoes").param("dataInicio", "2024-01-01").param("dataFim", "2024-12-31")
                            .param("resultado", result).param("itens", "50"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.itens[*].resultado").value(everyItem(is(result.toUpperCase().replace('-', '_')))));
        }
        mvc.perform(get("/api/votacoes").param("resultado", "talvez")).andExpect(status().isBadRequest());
    }

    @Test
    void votingEventDetailWithCohesionAndDissenters() throws Exception {
        // Voting event 5: only João Ação votes Sim; Maria Souza diverges from PAB.
        mvc.perform(get("/api/votacoes/{id}", "50001-5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placar.sim").value(1))
                .andExpect(jsonPath("$.placar.nao").value(4))
                .andExpect(jsonPath("$.orientacoes", hasSize(4)))
                .andExpect(jsonPath("$.votos", hasSize(5)))
                .andExpect(jsonPath("$.dissidentes[*].deputado.id").value(contains(10002)))
                .andExpect(jsonPath("$.partidos[?(@.partido == 'PAB')].coesao").value(contains(0.0)))
                .andExpect(jsonPath("$.partidos[?(@.partido == 'PCD')].coesao").value(contains(1.0)));

        mvc.perform(get("/api/votacoes/{id}", "99999-1")).andExpect(status().isNotFound());
    }

    @Test
    void proposalsWithTextSearch() throws Exception {
        // Without a type, only those that can become law (the REQ is left out).
        mvc.perform(get("/api/proposicoes"))
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/proposicoes").param("q", "educacao"))
                .andExpect(jsonPath("$.itens[*].titulo").value(contains("PL 100/2024")));
        mvc.perform(get("/api/proposicoes").param("tipo", "REQ"))
                .andExpect(jsonPath("$.itens[*].titulo").value(contains("REQ 300/2024")));
    }

    @Test
    void proposalDetail() throws Exception {
        mvc.perform(get("/api/proposicoes/{id}", 50001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("PL 100/2024"))
                .andExpect(jsonPath("$.autores[*].deputadoId").value(contains(10001, 10002)))
                .andExpect(jsonPath("$.temas").value(contains("Educação")))
                .andExpect(jsonPath("$.tramitacoes", hasSize(2)))
                .andExpect(jsonPath("$.relator.id").value(10002))
                .andExpect(jsonPath("$.orgaoAtual.sigla").value("CEDU"))
                .andExpect(jsonPath("$.votacoes[*].id").value(contains("50001-1")));
    }

    @Test
    void proposalOutsideDatabaseIsQueuedAndResponds202() throws Exception {
        mvc.perform(get("/api/proposicoes/{id}", 59999))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Retry-After", "20"))
                .andExpect(jsonPath("$.recurso").value("proposição"));

        int queued = jdbc.sql("""
                        SELECT count(*) FROM controle.fila_sob_demanda
                         WHERE recurso = 'proposicao' AND id_externo = '59999' AND status = 'PENDENTE'
                        """).query(Integer.class).single();
        assertThat(queued).isEqualTo(1);
    }

    @Test
    void partiesAndDetail() throws Exception {
        mvc.perform(get("/api/partidos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sigla").value(contains("PAB", "PCD", "MDN")))
                .andExpect(jsonPath("$[0].bancada").value(2));

        // João Ação switched from MDN to PAB in 2024.
        mvc.perform(get("/api/partidos/{id}", 90001))
                .andExpect(jsonPath("$.membros", hasSize(2)))
                .andExpect(jsonPath("$.entradas[*].deputado.id").value(contains(10001)))
                .andExpect(jsonPath("$.entradas[0].outroPartido").value("MDN"));
    }

    @Test
    void caucusCountsEndedTerm() throws Exception {
        // In an ended legislative term, each deputy's most recent record is 'Fim de Mandato', not 'Exercício'.
        // The caucus size must count them — otherwise it comes out 0 for everyone (João Ação was MDN in term 56).
        mvc.perform(get("/api/partidos").param("legislatura", "56"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.sigla == 'MDN')].bancada").value(contains(1)));
    }

    @Test
    void bodiesAndAgenda() throws Exception {
        mvc.perform(get("/api/orgaos"))
                .andExpect(jsonPath("$.itens[*].sigla").value(contains("CEDU")));

        mvc.perform(get("/api/orgaos/{id}", 2001).param("ano", "2024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membros", hasSize(2)))
                .andExpect(jsonPath("$.reunioesRealizadas").value(1))
                .andExpect(jsonPath("$.reunioesCanceladas").value(1))
                .andExpect(jsonPath("$.proposicoesAguardando").value(2));

        mvc.perform(get("/api/eventos").param("dataInicio", "2024-03-01").param("dataFim", "2024-03-31"))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.itens[0].orgaos").value(contains("CEDU")));
    }

    @Test
    void frontsAndDetail() throws Exception {
        mvc.perform(get("/api/frentes"))
                .andExpect(jsonPath("$.total").value(2));

        mvc.perform(get("/api/frentes/{id}", 80002))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coordenador.id").value(10003))
                .andExpect(jsonPath("$.membros", hasSize(3)))
                // "Coordernador", with the typo from the Chamber's file, is normalized during the data load.
                .andExpect(jsonPath("$.membros[?(@.deputado.id == 10003)].cargo").value(contains("Coordenador")));
    }

    @Test
    void analyses() throws Exception {
        mvc.perform(get("/api/analises/proximidade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votacoes").value(35))
                .andExpect(jsonPath("$.pontos", hasSize(5)))
                // 5 deputies: k from 2 to 4 in the silhouette; only k = 2 and 3 go to the map, one group per point
                // in each
                .andExpect(jsonPath("$.silhuetas[*].k").value(contains(2, 3, 4)))
                .andExpect(jsonPath("$.agrupamentos[*].k").value(contains(2, 3)))
                .andExpect(jsonPath("$.agrupamentos[1].grupos", hasSize(3)))
                .andExpect(jsonPath("$.pontos[0].grupos", hasSize(2)))
                .andExpect(jsonPath("$.kSugerido").isNumber())
                .andExpect(jsonPath("$.varianciaX").isNumber());

        mvc.perform(get("/api/analises/frentes").param("minimoMembros", "2"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].jaccard").value(0.5))
                .andExpect(jsonPath("$[0].membrosEmComum").value(2))
                .andExpect(jsonPath("$[0].membrosA").isNumber())
                .andExpect(jsonPath("$[0].membrosB").isNumber());

        // PL 200 spent 66 days in CEDU; PL 100, 19 days in the Plenary.
        mvc.perform(get("/api/analises/gargalos").param("ano", "2024").param("minimoPassagens", "1"))
                .andExpect(jsonPath("$[*].orgao.sigla").value(contains("CEDU", "PLEN")))
                .andExpect(jsonPath("$[0].paradasAgora").value(2));
    }

    @Test
    void referencesAndGlobalSearch() throws Exception {
        mvc.perform(get("/api/referencias"))
                .andExpect(jsonPath("$.legislaturaAtual").value(57))
                .andExpect(jsonPath("$.partidos", hasSize(3)))
                .andExpect(jsonPath("$.categoriasDespesa", hasSize(2)));

        mvc.perform(get("/api/busca").param("q", "joao"))
                .andExpect(jsonPath("$.deputados[0].id").value("10001"));
        mvc.perform(get("/api/busca").param("q", "pl 100/2024"))
                .andExpect(jsonPath("$.proposicoes[*].id").value(contains("50001")));
        mvc.perform(get("/api/busca").param("q", "saneamento"))
                .andExpect(jsonPath("$.proposicoes[*].id").value(contains("50002")))
                .andExpect(jsonPath("$.frentes[*].id").value(contains("80002")));
    }

    @Test
    void dataStatusReport() throws Exception {
        mvc.perform(get("/api/sobre/dados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.deputados").value(5))
                .andExpect(jsonPath("$.totais.votacoes").value(36))
                .andExpect(jsonPath("$.totais.votos").value(170))
                .andExpect(jsonPath("$.totais.despesas").value(15))
                .andExpect(jsonPath("$.cargas[*].recurso").value(hasItem("despesas")))
                // Expenses go through the real ingestion path: downloaded file, with URL and hash.
                .andExpect(jsonPath("$.cargas[?(@.recurso == 'despesas')].origem").value(hasItem(endsWith("Ano-2024.csv.zip"))))
                .andExpect(jsonPath("$.cargas[?(@.recurso == 'despesas')].sha256").value(hasItem(matchesPattern("[0-9a-f]{64}"))))
                .andExpect(jsonPath("$.cargas[?(@.recurso == 'despesas')].cargaId").value(hasItem(greaterThan(0))));
    }
}
