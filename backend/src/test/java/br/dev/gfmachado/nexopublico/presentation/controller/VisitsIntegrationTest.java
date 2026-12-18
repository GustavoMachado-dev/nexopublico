package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.application.service.VisitCounter;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recording through the site server and reading the counts. Clears the visit tables at the end of each test. */
class VisitsIntegrationTest extends IntegrationTest {

    private static final String FIREFOX = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";
    private static final String CHROME = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/140.0 Safari/537.36";

    @Autowired
    private VisitCounter counter;

    @AfterEach
    void clear() {
        // Counts still in memory would be written into the next test's day.
        counter.flush();
        jdbc.sql("DELETE FROM controle.visita_hash").update();
        jdbc.sql("DELETE FROM leitura.visitas_dia").update();
        jdbc.sql("DELETE FROM leitura.origens_dia").update();
        jdbc.sql("DELETE FROM leitura.acessos_arquivo_dia").update();
    }

    @Test
    void sameBrowserCountsOneVisitAndManyPages() throws Exception {
        visit("200.1.2.3", FIREFOX).andExpect(status().isNoContent());
        visit("200.1.2.3", FIREFOX).andExpect(status().isNoContent());
        visit("200.1.2.3", CHROME).andExpect(status().isNoContent());
        visit("200.1.2.3", "Mozilla/5.0 (compatible; Googlebot/2.1)").andExpect(status().isNoContent());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hoje.visitas").value(2))
                .andExpect(jsonPath("$.hoje.paginas").value(3))
                .andExpect(jsonPath("$.hoje.inicio").value(Dates.today().toString()))
                .andExpect(jsonPath("$.total.visitas").value(2))
                .andExpect(jsonPath("$.desde").value(Dates.today().toString()));
    }

    @Test
    void eachIpAddsAtMost30VisitsPerDay() throws Exception {
        // Dedicated IP: the per-IP count is kept in memory and lasts for the whole context.
        for (int i = 0; i < 35; i++) {
            visit("200.9.9.9", FIREFOX.replace("140.0", "140." + i)).andExpect(status().isNoContent());
        }
        visit("200.9.9.10", FIREFOX).andExpect(status().isNoContent());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.hoje.visitas").value(31))
                .andExpect(jsonPath("$.hoje.paginas").value(36));
    }

    @Test
    void readingsWaitingForFlushHoldNoConnection() throws Exception {
        // More readings than the pool's 10 connections, all waiting for a flush in progress (the test holds the
        // counter's lock). A reading that held a connection while it waited left none for the flush.
        counter.register(Dates.today(), true);
        List<Thread> readers = new ArrayList<>();
        List<Integer> statuses = Collections.synchronizedList(new ArrayList<>());
        synchronized (counter) {
            for (int i = 0; i < 12; i++) {
                Thread reader = new Thread(() -> {
                    try {
                        statuses.add(mvc.perform(get("/api/sobre/visitas")).andReturn().getResponse().getStatus());
                    } catch (Exception e) {
                        statuses.add(-1);
                    }
                });
                reader.start();
                readers.add(reader);
            }
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (readers.stream().anyMatch(t -> t.getState() != Thread.State.BLOCKED) && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
        }
        for (Thread reader : readers) {
            reader.join(15_000);
        }

        assertThat(statuses).hasSize(12).containsOnly(200);
        mvc.perform(get("/api/sobre/visitas")).andExpect(jsonPath("$.hoje.visitas").value(1));
    }

    @Test
    void periodsSumDailyVisits() throws Exception {
        var today = Dates.today();
        jdbc.sql("INSERT INTO leitura.visitas_dia (dia, visitas, paginas) VALUES (:a, 10, 30), (:b, 5, 9)")
                .param("a", today.minusYears(1)).param("b", today).update();

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.hoje.visitas").value(5))
                .andExpect(jsonPath("$.ano.visitas").value(5))
                .andExpect(jsonPath("$.total.visitas").value(15))
                .andExpect(jsonPath("$.total.paginas").value(39))
                .andExpect(jsonPath("$.desde").value(today.minusYears(1).toString()));
    }

    @Test
    void originIsFromFirstPageOfDay() throws Exception {
        visit("200.2.2.2", FIREFOX, "https://www.g1.globo.com/politica/", null).andExpect(status().isNoContent());
        visit("200.2.2.2", FIREFOX, "https://t.co/abc", null).andExpect(status().isNoContent());
        visit("200.2.2.3", FIREFOX, null, null).andExpect(status().isNoContent());
        visit("200.2.2.4", FIREFOX, "https://jornal.exemplo.com.br/materia", "incorporado").andExpect(status().isNoContent());

        assertThat(origins()).containsExactlyInAnyOrder("pagina|g1.globo.com|1", "pagina||1", "incorporado|jornal.exemplo.com.br|1");
    }

    @Test
    void originsBelowMinimumAreSummedIntoOthers() throws Exception {
        var today = Dates.today();
        jdbc.sql("""
                INSERT INTO leitura.origens_dia (dia, tipo, origem, visitas) VALUES
                    (:hoje, 'pagina', 'google.com', 7), (:ontem, 'pagina', 'google.com', 1),
                    (:hoje, 'pagina', 'blog.exemplo.com', 2), (:hoje, 'pagina', 'intranet.exemplo.com', 1),
                    (:hoje, 'pagina', '', 3), (:antigo, 'pagina', 'antigo.com', 50)
                """).param("hoje", today).param("ontem", today.minusDays(1)).param("antigo", today.minusDays(30)).update();

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.origens.minimoPorOrigem").value(5))
                .andExpect(jsonPath("$.origens.inicio").value(today.minusDays(29).toString()))
                .andExpect(jsonPath("$.origens.visitas.length()").value(3))
                .andExpect(jsonPath("$.origens.visitas[0].origem").value("google.com"))
                .andExpect(jsonPath("$.origens.visitas[0].visitas").value(8))
                .andExpect(jsonPath("$.origens.visitas[1].origem").value(""))
                .andExpect(jsonPath("$.origens.visitas[2].origem").value("*"))
                .andExpect(jsonPath("$.origens.visitas[2].visitas").value(3));
    }

    @Test
    void aboveDailyCapOriginCountsAsOthers() throws Exception {
        jdbc.sql("""
                INSERT INTO leitura.origens_dia (dia, tipo, origem, visitas)
                SELECT :hoje, 'pagina', 'site' || g || '.com', 1 FROM generate_series(1, 500) g
                """).param("hoje", Dates.today()).update();

        visit("200.3.3.3", FIREFOX, "https://site1.com/", null).andExpect(status().isNoContent());
        visit("200.3.3.4", FIREFOX, "https://novo.com/", null).andExpect(status().isNoContent());

        assertThat(origins()).contains("pagina|site1.com|2", "pagina|*|1").doesNotContain("pagina|novo.com|1");
    }

    @Test
    void fileAccessesCountByPlatformAndFeed() throws Exception {
        access("imagem", null, "WhatsApp/2.23.20.0").andExpect(status().isNoContent());
        access("imagem", null, "facebookexternalhit/1.1").andExpect(status().isNoContent());
        access("imagem", null, "WhatsApp/2.24").andExpect(status().isNoContent());
        access("feed", "deputado", "Feedly/1.0").andExpect(status().isNoContent());
        access("feed", "inventado", "Feedly/1.0").andExpect(status().isNoContent());
        access("download", "despesas", "x").andExpect(status().isBadRequest());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.origens.arquivos.length()").value(3))
                .andExpect(jsonPath("$.origens.arquivos[?(@.tipo == 'imagem' && @.detalhe == 'whatsapp')].requisicoes").value(2))
                .andExpect(jsonPath("$.origens.arquivos[?(@.tipo == 'feed')].detalhe").value("deputado"));
        // File accesses are not visits.
        mvc.perform(get("/api/sobre/visitas")).andExpect(jsonPath("$.hoje.paginas").value(0));
    }

    @Test
    void recordingRequiresInternalCredential() throws Exception {
        mvc.perform(post("/interno/visitas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/interno/visitas").with(httpBasic("admin", "teste")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    private ResultActions visit(String ip, String userAgent) throws Exception {
        return visit(ip, userAgent, null, null);
    }

    private ResultActions visit(String ip, String userAgent, String referer, String kind) throws Exception {
        var body = new java.util.LinkedHashMap<String, String>();
        body.put("ip", ip);
        body.put("userAgent", userAgent);
        if (referer != null) body.put("referer", referer);
        if (kind != null) body.put("tipo", kind);
        return mvc.perform(post("/interno/visitas").with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions access(String kind, String detail, String userAgent) throws Exception {
        var body = new java.util.LinkedHashMap<String, String>();
        body.put("tipo", kind);
        if (detail != null) body.put("detalhe", detail);
        body.put("userAgent", userAgent);
        return mvc.perform(post("/interno/acessos").with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** JSON object of plain text values (no quotes or slashes), enough for these tests. */
    private static String json(java.util.Map<String, String> fields) {
        return fields.entrySet().stream().map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
                .collect(java.util.stream.Collectors.joining(",", "{", "}"));
    }

    /** Rows of leitura.origens_dia as "tipo|origem|visitas". */
    private java.util.List<String> origins() {
        return jdbc.sql("SELECT tipo || '|' || origem || '|' || visitas FROM leitura.origens_dia").query(String.class).list();
    }
}
