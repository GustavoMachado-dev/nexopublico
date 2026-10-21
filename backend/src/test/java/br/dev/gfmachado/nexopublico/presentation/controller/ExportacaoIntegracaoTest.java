package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.core.model.CampoExportacao;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoRegistroPorta;
import br.dev.gfmachado.nexopublico.infrastructure.seguranca.LimiteRequisicoesFilter;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base para download. As cargas de despesas e resumos da base de teste passam por SincronizacaoService, que gera
 * os arquivos de despesas e de métricas do ano: o teste confere o arquivo servido contra o banco e a API.
 */
class ExportacaoIntegracaoTest extends IntegracaoTest {

    private static final String DESPESAS = "/api/dados/despesas/" + ANO + ".csv.gz";

    @Autowired ExportacaoPorta exportacao;
    @Autowired ExportacaoRegistroPorta registro;
    @Autowired ArmazenamentoExportacaoPorta armazenamento;
    @Autowired SincronizacaoService sincronizacao;

    @Test
    void arquivoQueSumiuDoDiscoNaoApareceEEGeradoDeNovo() throws Exception {
        String arquivo = registro.atual(ConjuntoExportacao.DESPESAS, ANO).orElseThrow().arquivo();
        Files.delete(armazenamento.caminho(arquivo));

        mvc.perform(get("/api/dados"))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[*]", hasSize(0)));
        mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.44"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"));

        assertThat(sincronizacao.repararExportacoes()).extracting(e -> e.conjunto()).containsExactly(ConjuntoExportacao.DESPESAS);
        assertThat(armazenamento.existe(arquivo)).isTrue();
        mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.44")).andExpect(status().isOk());
        assertThat(sincronizacao.repararExportacoes()).isEmpty();
    }

    @Test
    void cabecalhoDeCadaConjuntoEOdoDicionario() {
        for (ConjuntoExportacao c : ConjuntoExportacao.values()) {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            exportacao.escrever(c, ANO, saida);
            String cabecalho = saida.toString(StandardCharsets.UTF_8).lines().findFirst().orElse("");
            List<String> campos = exportacao.dicionario(c).campos().stream().map(CampoExportacao::nome).toList();
            assertThat(List.of(cabecalho.split(","))).as(c.codigo()).isEqualTo(campos);
        }
    }

    @Test
    void catalogoTemOsSeisConjuntosEOsArquivosGerados() throws Exception {
        mvc.perform(get("/api/dados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licenca.nome").value("CC-BY-4.0"))
                .andExpect(jsonPath("$.conjuntos", hasSize(6)))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].url").value(DESPESAS))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].origens[0].sha256")
                        .value(hasItem(matchesPattern("[0-9a-f]{64}"))));
    }

    @Test
    void arquivoConfereComOBancoEComOHash() throws Exception {
        String catalogo = mvc.perform(get("/api/dados")).andReturn().getResponse().getContentAsString();
        @SuppressWarnings("unchecked")
        String sha = ((List<String>) JsonPath.read(catalogo, "$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].sha256")).getFirst();

        MockHttpServletResponse r = mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.40"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/gzip"))
                .andExpect(header().string("ETag", "\"" + sha + "\""))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"nexopublico-despesas-" + ANO + ".csv.gz\""))
                .andReturn().getResponse();
        byte[] corpo = r.getContentAsByteArray();
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(corpo))).isEqualTo(sha);

        List<String> linhas = csv(corpo);
        assertThat(linhas.getFirst()).isEqualTo("ano,mes,data_documento,deputado_id,deputado_nome,partido,uf,categoria,"
                + "fornecedor_documento,fornecedor_nome,num_documento,parcela,valor_documento_reais,valor_glosa_reais,"
                + "valor_liquido_reais,url_documento");
        long noBanco = jdbc.sql("SELECT count(*) FROM core.despesa WHERE ano = :ano").param("ano", ANO).query(Long.class).single();
        assertThat(linhas).hasSize((int) noBanco + 1);
        // Nenhum CPF completo: documento com 11 dígitos sai mascarado.
        assertThat(linhas.stream().skip(1).map(l -> l.split(",")[8])).noneMatch(d -> d.matches("\\d{11}"));
    }

    @Test
    void metricasRefazemOsNumerosDaApi() throws Exception {
        List<String> linhas = csv(mvc.perform(get("/api/dados/metricas-deputados/" + ANO + ".csv.gz")
                        .requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.41"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        List<String> colunas = List.of(linhas.getFirst().split(","));
        assertThat(linhas).hasSizeGreaterThan(1);
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] v = linha.split(",", -1);
            String id = v[colunas.indexOf("deputado_id")];
            String perfil = mvc.perform(get("/api/deputados/" + id).param("legislatura", v[colunas.indexOf("legislatura")]))
                    .andReturn().getResponse().getContentAsString();
            // A base de teste tem um ano só: a soma da legislatura é o próprio ano.
            assertThat(((Number) JsonPath.read(perfil, "$.metricas.presencaVotacoes.parte")).intValue())
                    .as("votos registrados de %s", id).isEqualTo(Integer.parseInt(v[colunas.indexOf("votos_registrados")]));
            assertThat(((Number) JsonPath.read(perfil, "$.metricas.presencaVotacoes.total")).intValue())
                    .as("votações em exercício de %s", id).isEqualTo(Integer.parseInt(v[colunas.indexOf("votacoes_em_exercicio")]));
        }
    }

    @Test
    void revalidacaoEContinuacaoDeDownload() throws Exception {
        String etag = mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.42"))
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(get(DESPESAS).header("If-None-Match", etag)).andExpect(status().isNotModified());
        mvc.perform(get(DESPESAS).header("Range", "bytes=10-19"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Length", "10"));
    }

    @Test
    void cotaDeDownloadsPorIp() throws Exception {
        for (int i = 0; i < 30; i++) {
            mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.43")).andExpect(status().isOk());
        }
        mvc.perform(get(DESPESAS).requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.43"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.limite").value("cota"));
        // Continuar um download não gasta a cota.
        mvc.perform(get(DESPESAS).header("Range", "bytes=100-").requestAttr(LimiteRequisicoesFilter.ATRIBUTO_CLIENTE, "198.51.100.43"))
                .andExpect(status().isPartialContent());
    }

    @Test
    void pacoteDeDadosDescreveOsArquivos() throws Exception {
        mvc.perform(get("/api/dados/despesas/datapackage.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("nexopublico-despesas"))
                .andExpect(jsonPath("$.licenses[0].name").value("CC-BY-4.0"))
                .andExpect(jsonPath("$.resources[0].path").value(ANO + ".csv.gz"))
                .andExpect(jsonPath("$.resources[0].hash").value(startsWith("sha256:")))
                .andExpect(jsonPath("$.resources[0].schema.fields", hasSize(16)));
    }

    @Test
    void conjuntoOuArquivoInexistente() throws Exception {
        mvc.perform(get("/api/dados/inventado/" + ANO + ".csv.gz")).andExpect(status().isNotFound());
        mvc.perform(get("/api/dados/despesas/1999.csv.gz")).andExpect(status().isNotFound());
        mvc.perform(get("/api/dados/despesas/x.zip")).andExpect(status().isNotFound());
        mvc.perform(get("/api/dados/inventado/datapackage.json")).andExpect(status().isNotFound());
    }

    private static List<String> csv(byte[] gzip) throws IOException {
        try (var in = new GZIPInputStream(new ByteArrayInputStream(gzip))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
    }
}
