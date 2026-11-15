package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.EmailCapture;
import br.dev.gfmachado.nexopublico.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Base dos testes das funcionalidades de conta (alertas, relatórios): criar conta e chamar /interno/conta. */
abstract class AccountIntegrationTest extends IntegrationTest {

    static final String PASSWORD = "uma senha longa o bastante";

    static String novoEmail() {
        return "conta-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    String newAccount() throws Exception {
        return newAccount(novoEmail());
    }

    /** Cadastra, confirma e devolve a sessão. */
    String newAccount(String email) throws Exception {
        account("/cadastro", Map.of("email", email, "senha", PASSWORD, "ip", "192.0.2." + (Math.abs(email.hashCode()) % 250),
                "nome", "Maria da Silva", "nascimento", "1990-05-17", "uf", "PE", "perfil", "PESQUISADOR", "aceite", true))
                .andExpect(status().isAccepted());
        String body = account("/cadastro/confirmar", Map.of("email", email, "codigo", EmailCapture.codeFor(email)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.sessao");
    }

    ResultActions account(String caminho, Map<String, ?> body) throws Exception {
        return mvc.perform(post("/interno/conta" + caminho).with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** JSON de valores simples: texto (escapado), números, booleanos, mapas e listas. */
    static String json(Object v) {
        if (v == null) return "null";
        if (v instanceof Boolean || v instanceof Number) return v.toString();
        if (v instanceof Map<?, ?> m) {
            return new LinkedHashMap<>(m).entrySet().stream().map(e -> json(e.getKey().toString()) + ":" + json(e.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (v instanceof List<?> l) return l.stream().map(AccountIntegrationTest::json).collect(Collectors.joining(",", "[", "]"));
        return "\"" + v.toString().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}
