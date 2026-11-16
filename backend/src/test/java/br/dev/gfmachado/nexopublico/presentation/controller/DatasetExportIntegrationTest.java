package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.model.ExportField;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import br.dev.gfmachado.nexopublico.infrastructure.security.RateLimitFilter;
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
 * Downloadable dataset. The test dataset's expense and summary data loads go through SynchronizationService, which
 * generates the year's expense and metrics files: the test checks the served file against the database and the API.
 */
class DatasetExportIntegrationTest extends IntegrationTest {

    private static final String EXPENSES = "/api/dados/despesas/" + YEAR + ".csv.gz";

    @Autowired DatasetExportPort export;
    @Autowired DatasetExportRecordPort registryEntry;
    @Autowired ExportStoragePort storage;
    @Autowired SynchronizationService synchronization;

    @Test
    void fileMissingFromDiskIsHiddenAndRegenerated() throws Exception {
        String file = registryEntry.current(ExportDataset.DESPESAS, YEAR).orElseThrow().file();
        Files.delete(storage.path(file));

        mvc.perform(get("/api/dados"))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[*]", hasSize(0)));
        mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.44"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Cache-Control", "no-store"));

        assertThat(synchronization.repairExports()).extracting(e -> e.dataset()).containsExactly(ExportDataset.DESPESAS);
        assertThat(storage.exists(file)).isTrue();
        mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.44")).andExpect(status().isOk());
        assertThat(synchronization.repairExports()).isEmpty();
    }

    @Test
    void eachDatasetHeaderMatchesDictionary() {
        for (ExportDataset c : ExportDataset.values()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            export.write(c, YEAR, output);
            String header = output.toString(StandardCharsets.UTF_8).lines().findFirst().orElse("");
            List<String> fields = export.dictionary(c).fields().stream().map(ExportField::name).toList();
            assertThat(List.of(header.split(","))).as(c.code()).isEqualTo(fields);
        }
    }

    @Test
    void catalogHasSixDatasetsAndGeneratedFiles() throws Exception {
        mvc.perform(get("/api/dados"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licenca.nome").value("CC-BY-4.0"))
                .andExpect(jsonPath("$.conjuntos", hasSize(6)))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].url").value(EXPENSES))
                .andExpect(jsonPath("$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].origens[0].sha256")
                        .value(hasItem(matchesPattern("[0-9a-f]{64}"))));
    }

    @Test
    void fileMatchesDatabaseAndHash() throws Exception {
        String catalog = mvc.perform(get("/api/dados")).andReturn().getResponse().getContentAsString();
        @SuppressWarnings("unchecked")
        String sha = ((List<String>) JsonPath.read(catalog, "$.conjuntos[?(@.conjunto == 'despesas')].arquivos[0].sha256")).getFirst();

        MockHttpServletResponse r = mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.40"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/gzip"))
                .andExpect(header().string("ETag", "\"" + sha + "\""))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"nexopublico-despesas-" + YEAR + ".csv.gz\""))
                .andReturn().getResponse();
        byte[] body = r.getContentAsByteArray();
        assertThat(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body))).isEqualTo(sha);

        List<String> rows = csv(body);
        assertThat(rows.getFirst()).isEqualTo("ano,mes,data_documento,deputado_id,deputado_nome,partido,uf,categoria,"
                + "fornecedor_documento,fornecedor_nome,num_documento,parcela,valor_documento_reais,valor_glosa_reais,"
                + "valor_liquido_reais,url_documento");
        long inDatabase = jdbc.sql("SELECT count(*) FROM core.despesa WHERE ano = :ano").param("ano", YEAR).query(Long.class).single();
        assertThat(rows).hasSize((int) inDatabase + 1);
        // No full CPF: an 11-digit document is output masked.
        assertThat(rows.stream().skip(1).map(l -> l.split(",")[8])).noneMatch(d -> d.matches("\\d{11}"));
    }

    @Test
    void metricsReproduceApiNumbers() throws Exception {
        List<String> rows = csv(mvc.perform(get("/api/dados/metricas-deputados/" + YEAR + ".csv.gz")
                        .requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.41"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        List<String> columns = List.of(rows.getFirst().split(","));
        assertThat(rows).hasSizeGreaterThan(1);
        for (String line : rows.subList(1, rows.size())) {
            String[] v = line.split(",", -1);
            String id = v[columns.indexOf("deputado_id")];
            String profile = mvc.perform(get("/api/deputados/" + id).param("legislatura", v[columns.indexOf("legislatura")]))
                    .andReturn().getResponse().getContentAsString();
            // The test dataset has a single year: the legislative term's sum is the year itself.
            assertThat(((Number) JsonPath.read(profile, "$.metricas.presencaVotacoes.parte")).intValue())
                    .as("votos registrados de %s", id).isEqualTo(Integer.parseInt(v[columns.indexOf("votos_registrados")]));
            assertThat(((Number) JsonPath.read(profile, "$.metricas.presencaVotacoes.total")).intValue())
                    .as("votações em exercício de %s", id).isEqualTo(Integer.parseInt(v[columns.indexOf("votacoes_em_exercicio")]));
        }
    }

    @Test
    void revalidationAndDownloadResume() throws Exception {
        String etag = mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.42"))
                .andReturn().getResponse().getHeader("ETag");
        mvc.perform(get(EXPENSES).header("If-None-Match", etag)).andExpect(status().isNotModified());
        mvc.perform(get(EXPENSES).header("Range", "bytes=10-19"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Length", "10"));
    }

    @Test
    void downloadQuotaPerIp() throws Exception {
        for (int i = 0; i < 30; i++) {
            mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.43")).andExpect(status().isOk());
        }
        mvc.perform(get(EXPENSES).requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.43"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.limite").value("cota"));
        // Resuming a download does not use up the quota.
        mvc.perform(get(EXPENSES).header("Range", "bytes=100-").requestAttr(RateLimitFilter.CLIENT_ATTRIBUTE, "198.51.100.43"))
                .andExpect(status().isPartialContent());
    }

    @Test
    void dataPackageDescribesFiles() throws Exception {
        mvc.perform(get("/api/dados/despesas/datapackage.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("nexopublico-despesas"))
                .andExpect(jsonPath("$.licenses[0].name").value("CC-BY-4.0"))
                .andExpect(jsonPath("$.resources[0].path").value(YEAR + ".csv.gz"))
                .andExpect(jsonPath("$.resources[0].hash").value(startsWith("sha256:")))
                .andExpect(jsonPath("$.resources[0].schema.fields", hasSize(16)));
    }

    @Test
    void missingDatasetOrFile() throws Exception {
        mvc.perform(get("/api/dados/inventado/" + YEAR + ".csv.gz")).andExpect(status().isNotFound());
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
