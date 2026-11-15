package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro pelo servidor do site e leitura das contagens. Limpa as tabelas de visitas ao fim de cada teste. */
class VisitsIntegrationTest extends IntegrationTest {

    private static final String FIREFOX = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";
    private static final String CHROME = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/140.0 Safari/537.36";

    @AfterEach
    void limpar() {
        jdbc.sql("DELETE FROM controle.visita_hash").update();
        jdbc.sql("DELETE FROM leitura.visitas_dia").update();
        jdbc.sql("DELETE FROM leitura.origens_dia").update();
        jdbc.sql("DELETE FROM leitura.acessos_arquivo_dia").update();
    }

    @Test
    void mesmoNavegadorContaUmaVisitaEVariasPaginas() throws Exception {
        visita("200.1.2.3", FIREFOX).andExpect(status().isNoContent());
        visita("200.1.2.3", FIREFOX).andExpect(status().isNoContent());
        visita("200.1.2.3", CHROME).andExpect(status().isNoContent());
        visita("200.1.2.3", "Mozilla/5.0 (compatible; Googlebot/2.1)").andExpect(status().isNoContent());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hoje.visitas").value(2))
                .andExpect(jsonPath("$.hoje.paginas").value(3))
                .andExpect(jsonPath("$.hoje.inicio").value(Dates.hoje().toString()))
                .andExpect(jsonPath("$.total.visitas").value(2))
                .andExpect(jsonPath("$.desde").value(Dates.hoje().toString()));
    }

    @Test
    void cadaIpSomaNoMaximo30VisitasPorDia() throws Exception {
        // IP próprio: a contagem por IP fica em memória e dura o contexto inteiro.
        for (int i = 0; i < 35; i++) {
            visita("200.9.9.9", FIREFOX.replace("140.0", "140." + i)).andExpect(status().isNoContent());
        }
        visita("200.9.9.10", FIREFOX).andExpect(status().isNoContent());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.hoje.visitas").value(31))
                .andExpect(jsonPath("$.hoje.paginas").value(36));
    }

    @Test
    void periodosSomamAsVisitasDiarias() throws Exception {
        var hoje = Dates.hoje();
        jdbc.sql("INSERT INTO leitura.visitas_dia (dia, visitas, paginas) VALUES (:a, 10, 30), (:b, 5, 9)")
                .param("a", hoje.minusYears(1)).param("b", hoje).update();

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.hoje.visitas").value(5))
                .andExpect(jsonPath("$.ano.visitas").value(5))
                .andExpect(jsonPath("$.total.visitas").value(15))
                .andExpect(jsonPath("$.total.paginas").value(39))
                .andExpect(jsonPath("$.desde").value(hoje.minusYears(1).toString()));
    }

    @Test
    void origemEADaPrimeiraPaginaDoDia() throws Exception {
        visita("200.2.2.2", FIREFOX, "https://www.g1.globo.com/politica/", null).andExpect(status().isNoContent());
        visita("200.2.2.2", FIREFOX, "https://t.co/abc", null).andExpect(status().isNoContent());
        visita("200.2.2.3", FIREFOX, null, null).andExpect(status().isNoContent());
        visita("200.2.2.4", FIREFOX, "https://jornal.exemplo.com.br/materia", "incorporado").andExpect(status().isNoContent());

        assertThat(origens()).containsExactlyInAnyOrder("pagina|g1.globo.com|1", "pagina||1", "incorporado|jornal.exemplo.com.br|1");
    }

    @Test
    void origensAbaixoDoMinimoSaemSomadasEmOutras() throws Exception {
        var hoje = Dates.hoje();
        jdbc.sql("""
                INSERT INTO leitura.origens_dia (dia, tipo, origem, visitas) VALUES
                    (:hoje, 'pagina', 'google.com', 7), (:ontem, 'pagina', 'google.com', 1),
                    (:hoje, 'pagina', 'blog.exemplo.com', 2), (:hoje, 'pagina', 'intranet.exemplo.com', 1),
                    (:hoje, 'pagina', '', 3), (:antigo, 'pagina', 'antigo.com', 50)
                """).param("hoje", hoje).param("ontem", hoje.minusDays(1)).param("antigo", hoje.minusDays(30)).update();

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.origens.minimoPorOrigem").value(5))
                .andExpect(jsonPath("$.origens.inicio").value(hoje.minusDays(29).toString()))
                .andExpect(jsonPath("$.origens.visitas.length()").value(3))
                .andExpect(jsonPath("$.origens.visitas[0].origem").value("google.com"))
                .andExpect(jsonPath("$.origens.visitas[0].visitas").value(8))
                .andExpect(jsonPath("$.origens.visitas[1].origem").value(""))
                .andExpect(jsonPath("$.origens.visitas[2].origem").value("*"))
                .andExpect(jsonPath("$.origens.visitas[2].visitas").value(3));
    }

    @Test
    void acimaDoTetoDiarioAOrigemContaEmOutras() throws Exception {
        jdbc.sql("""
                INSERT INTO leitura.origens_dia (dia, tipo, origem, visitas)
                SELECT :hoje, 'pagina', 'site' || g || '.com', 1 FROM generate_series(1, 500) g
                """).param("hoje", Dates.hoje()).update();

        visita("200.3.3.3", FIREFOX, "https://site1.com/", null).andExpect(status().isNoContent());
        visita("200.3.3.4", FIREFOX, "https://novo.com/", null).andExpect(status().isNoContent());

        assertThat(origens()).contains("pagina|site1.com|2", "pagina|*|1").doesNotContain("pagina|novo.com|1");
    }

    @Test
    void acessosAArquivosContamPorPlataformaEFeed() throws Exception {
        acesso("imagem", null, "WhatsApp/2.23.20.0").andExpect(status().isNoContent());
        acesso("imagem", null, "facebookexternalhit/1.1").andExpect(status().isNoContent());
        acesso("imagem", null, "WhatsApp/2.24").andExpect(status().isNoContent());
        acesso("feed", "deputado", "Feedly/1.0").andExpect(status().isNoContent());
        acesso("feed", "inventado", "Feedly/1.0").andExpect(status().isNoContent());
        acesso("download", "despesas", "x").andExpect(status().isBadRequest());

        mvc.perform(get("/api/sobre/visitas"))
                .andExpect(jsonPath("$.origens.arquivos.length()").value(3))
                .andExpect(jsonPath("$.origens.arquivos[?(@.tipo == 'imagem' && @.detalhe == 'whatsapp')].requisicoes").value(2))
                .andExpect(jsonPath("$.origens.arquivos[?(@.tipo == 'feed')].detalhe").value("deputado"));
        // Acessos a arquivos não são visitas.
        mvc.perform(get("/api/sobre/visitas")).andExpect(jsonPath("$.hoje.paginas").value(0));
    }

    @Test
    void registroExigeACredencialInterna() throws Exception {
        mvc.perform(post("/interno/visitas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/interno/visitas").with(httpBasic("admin", "teste")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    private ResultActions visita(String ip, String userAgent) throws Exception {
        return visita(ip, userAgent, null, null);
    }

    private ResultActions visita(String ip, String userAgent, String referer, String tipo) throws Exception {
        var corpo = new java.util.LinkedHashMap<String, String>();
        corpo.put("ip", ip);
        corpo.put("userAgent", userAgent);
        if (referer != null) corpo.put("referer", referer);
        if (tipo != null) corpo.put("tipo", tipo);
        return mvc.perform(post("/interno/visitas").with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(corpo)));
    }

    private ResultActions acesso(String tipo, String detalhe, String userAgent) throws Exception {
        var corpo = new java.util.LinkedHashMap<String, String>();
        corpo.put("tipo", tipo);
        if (detalhe != null) corpo.put("detalhe", detalhe);
        corpo.put("userAgent", userAgent);
        return mvc.perform(post("/interno/acessos").with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(corpo)));
    }

    /** Objeto JSON de valores de texto simples (sem aspas nem barras), suficiente para estes testes. */
    private static String json(java.util.Map<String, String> campos) {
        return campos.entrySet().stream().map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
                .collect(java.util.stream.Collectors.joining(",", "{", "}"));
    }

    /** Linhas de leitura.origens_dia como "tipo|origem|visitas". */
    private java.util.List<String> origens() {
        return jdbc.sql("SELECT tipo || '|' || origem || '|' || visitas FROM leitura.origens_dia").query(String.class).list();
    }
}
