package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.CapturaEmails;
import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.application.service.AlertasService;
import br.dev.gfmachado.nexopublico.core.port.conta.EnvioEmailPorta;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.net.URI;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Alertas por e-mail (C2) de ponta a ponta: seguir, montar e enviar, avançar as marcas, descadastro. A base de
 * teste não muda: as "novidades" são produzidas recuando as marcas do item seguido para antes das últimas votações.
 */
class AlertasIntegracaoTest extends IntegracaoTest {

    private static final String SENHA = "uma senha longa o bastante";
    /** Uma quinta-feira: a frequência diária envia, a semanal não. */
    private static final LocalDate HOJE = LocalDate.of(2026, 10, 22);

    @Autowired AlertasService alertas;

    @Test
    void seguirValidaOItemENaoDuplica() throws Exception {
        String sessao = novaConta();
        conta("/seguir", item(sessao, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        conta("/seguir", item(sessao, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        conta("/seguir", item(sessao, "PLENARIO", "")).andExpect(status().isNoContent());
        conta("/seguir", item(sessao, "DEPUTADO", "99999")).andExpect(status().isNotFound());
        conta("/seguir", item(sessao, "PARTIDO", "1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("tipo"));
        conta("/seguir", item(sessao, "TEMA", "abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("alvo"));

        conta("/seguimentos", Map.of("sessao", sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frequencia").value("DIARIA"))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'DEPUTADO')].nome").value("João Ação"))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'PLENARIO')].nome").value("Votações do Plenário"));

        conta("/deixar-de-seguir", item(sessao, "PLENARIO", "")).andExpect(status().isNoContent());
        conta("/seguimentos", Map.of("sessao", sessao)).andExpect(jsonPath("$.itens.length()").value(1));
    }

    @Test
    void novidadeViraUmEmailEAsMarcasAvancam() throws Exception {
        String email = novoEmail();
        String sessao = novaConta(email);
        conta("/seguir", item(sessao, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        // Seguido desde 01/04/2024, avisado até a 33ª votação: a 34ª e a 35ª são novidade.
        recuarMarcas(email, "50001-33");

        int antes = CapturaEmails.ENVIADOS.size();
        alertas.enviar(HOJE);
        EnvioEmailPorta.Email alerta = CapturaEmails.ultimoPara(email).orElseThrow();
        assertThat(alerta.assunto()).isEqualTo("NexoPúblico: 2 novidades no que você segue (22/10/2026)");
        assertThat(alerta.texto()).contains("João Ação (deputado)", "Votou Sim: Votação nominal de teste nº 34",
                "/votacoes/50001-35", "/descadastro?u=");
        assertThat(alerta.descadastro()).isNotNull();

        // No mesmo dia, nada mais; no dia seguinte, sem novidade, nada é enviado.
        alertas.enviar(HOJE);
        alertas.enviar(HOJE.plusDays(1));
        assertThat(CapturaEmails.ENVIADOS.stream().filter(e -> e.para().equals(email) && e.assunto().contains("novidade")).count()).isEqualTo(1);
        assertThat(CapturaEmails.ENVIADOS.size()).isGreaterThan(antes);
        int marca = jdbc.sql("SELECT s.marca_votacao FROM conta.seguimento s JOIN conta.usuario u ON u.id = s.usuario_id WHERE u.email = :e")
                .param("e", email).query(Integer.class).single();
        int ultima = jdbc.sql("SELECT id FROM core.votacao WHERE id_camara = '50001-35'").query(Integer.class).single();
        assertThat(marca).isEqualTo(ultima);
    }

    @Test
    void semanalSoNaSegundaENenhumaNunca() throws Exception {
        String email = novoEmail();
        String sessao = novaConta(email);
        conta("/seguir", item(sessao, "PLENARIO", "")).andExpect(status().isNoContent());
        recuarMarcas(email, "50001-34");
        conta("/frequencia", Map.of("sessao", sessao, "frequencia", "SEMANAL")).andExpect(status().isNoContent());

        alertas.enviar(HOJE);
        assertThat(CapturaEmails.ultimoPara(email).orElseThrow().assunto()).as("quinta-feira: só o código do cadastro")
                .doesNotContain("novidade");
        alertas.enviar(LocalDate.of(2026, 10, 26));
        assertThat(CapturaEmails.ultimoPara(email).orElseThrow().assunto()).contains("1 novidade");

        conta("/frequencia", Map.of("sessao", sessao, "frequencia", "QUINZENAL")).andExpect(status().isBadRequest());
    }

    @Test
    void descadastroPeloLinkDesligaOsAlertas() throws Exception {
        String email = novoEmail();
        String sessao = novaConta(email);
        conta("/seguir", item(sessao, "PLENARIO", "")).andExpect(status().isNoContent());
        recuarMarcas(email, "50001-34");
        alertas.enviar(HOJE);

        Map<String, String> link = parametros(CapturaEmails.ultimoPara(email).orElseThrow().descadastro());
        conta("/descadastro", Map.of("usuario", Long.parseLong(link.get("u")) + 1, "token", link.get("t"))).andExpect(status().isBadRequest());
        conta("/descadastro", Map.of("usuario", link.get("u"), "token", link.get("t"))).andExpect(status().isNoContent());
        conta("/seguimentos", Map.of("sessao", sessao)).andExpect(jsonPath("$.frequencia").value("NENHUMA"))
                .andExpect(jsonPath("$.itens.length()").value(1));
        conta("/exportar", Map.of("sessao", sessao)).andExpect(jsonPath("$.alertas.itens[0].tipo").value("PLENARIO"));
    }

    // ---------------------------------------------------------------- auxiliares

    private void recuarMarcas(String email, String votacao) {
        jdbc.sql("""
                        UPDATE conta.seguimento SET criado_em = timestamptz '2024-04-01 12:00-03',
                               marca_votacao = (SELECT id FROM core.votacao WHERE id_camara = :v)
                         WHERE usuario_id = (SELECT id FROM conta.usuario WHERE email = :e)
                        """)
                .param("v", votacao).param("e", email).update();
    }

    private static Map<String, Object> item(String sessao, String tipo, String alvo) {
        return Map.of("sessao", sessao, "tipo", tipo, "alvo", alvo);
    }

    private static Map<String, String> parametros(String url) {
        return java.util.Arrays.stream(URI.create(url).getQuery().split("&"))
                .map(p -> p.split("=", 2)).collect(Collectors.toMap(p -> p[0], p -> p[1]));
    }

    private static String novoEmail() {
        return "alerta-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    private String novaConta() throws Exception {
        return novaConta(novoEmail());
    }

    /** Cadastra, confirma e devolve a sessão. */
    private String novaConta(String email) throws Exception {
        conta("/cadastro", Map.of("email", email, "senha", SENHA, "ip", "192.0.2." + (Math.abs(email.hashCode()) % 250),
                "nome", "Maria da Silva", "nascimento", "1990-05-17", "uf", "PE", "perfil", "PESQUISADOR", "aceite", true))
                .andExpect(status().isAccepted());
        String corpo = conta("/cadastro/confirmar", Map.of("email", email, "codigo", CapturaEmails.codigoPara(email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(corpo, "$.sessao");
    }

    private ResultActions conta(String caminho, Map<String, ?> corpo) throws Exception {
        return mvc.perform(post("/interno/conta" + caminho).with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(corpo)));
    }

    /** JSON de valores simples (texto sem aspas nem barras, números, booleanos). */
    private static String json(Map<String, ?> campos) {
        return new LinkedHashMap<>(campos).entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + (e.getValue() instanceof Boolean || e.getValue() instanceof Number
                        ? e.getValue().toString() : "\"" + e.getValue() + "\""))
                .collect(Collectors.joining(",", "{", "}"));
    }
}
