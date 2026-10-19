package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro pelo servidor do site e leitura das contagens. Limpa as tabelas de visitas ao fim de cada teste. */
class VisitasIntegracaoTest extends IntegracaoTest {

    private static final String FIREFOX = "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0";
    private static final String CHROME = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/140.0 Safari/537.36";

    @AfterEach
    void limpar() {
        jdbc.sql("DELETE FROM controle.visita_hash").update();
        jdbc.sql("DELETE FROM leitura.visitas_dia").update();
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
                .andExpect(jsonPath("$.hoje.inicio").value(Datas.hoje().toString()))
                .andExpect(jsonPath("$.total.visitas").value(2))
                .andExpect(jsonPath("$.desde").value(Datas.hoje().toString()));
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
        var hoje = Datas.hoje();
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
    void registroExigeACredencialInterna() throws Exception {
        mvc.perform(post("/interno/visitas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/interno/visitas").with(httpBasic("admin", "teste")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ip\":\"1.1.1.1\",\"userAgent\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    private ResultActions visita(String ip, String userAgent) throws Exception {
        return mvc.perform(post("/interno/visitas").with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ip\":\"" + ip + "\",\"userAgent\":\"" + userAgent + "\"}"));
    }
}
