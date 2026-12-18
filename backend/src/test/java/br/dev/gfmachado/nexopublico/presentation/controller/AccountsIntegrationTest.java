package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.EmailCapture;
import br.dev.gfmachado.nexopublico.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Accounts through the internal routes, end to end, with the captured e-mails (EmailCapture). Each test uses its own
 * e-mails and IPs: the per-e-mail and per-IP limits stay in memory for the whole context. In the tests, the interval
 * between two codes for the same e-mail is 1 s (application-test.properties).
 */
class AccountsIntegrationTest extends IntegrationTest {

    private static final String PASSWORD = "uma senha longa o bastante";

    @Test
    void confirmedRegistrationOpensSession() throws Exception {
        String email = newEmail();
        account("/cadastro", registration(email, PASSWORD, "198.51.100.1")).andExpect(status().isAccepted());
        assertThat(jdbc.sql("SELECT count(*) FROM conta.usuario WHERE email = :e").param("e", email).query(Integer.class).single())
                .as("a conta só existe depois do código").isZero();

        String session = confirmRegistration(email);
        account("/sessao", Map.of("sessao", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
        // In the database, only the token hash and the password hash.
        assertThat(jdbc.sql("SELECT senha_hash FROM conta.usuario WHERE email = :e").param("e", email).query(String.class).single())
                .startsWith("$argon2id$");
    }

    @Test
    void existingEmailRegistrationRespondsSameAndNotifiesOwner() throws Exception {
        String email = signUp();
        waitInterval();
        int before = EmailCapture.SENT.size();
        account("/cadastro", registration(email.toUpperCase(), PASSWORD, "198.51.100.2")).andExpect(status().isAccepted());
        assertThat(EmailCapture.SENT).hasSize(before + 1);
        assertThat(EmailCapture.lastFor(email).orElseThrow().subject()).contains("Tentativa de cadastro");
    }

    @Test
    void wrongCodeFiveTimesInvalidatesRegistration() throws Exception {
        String email = newEmail();
        account("/cadastro", registration(email, PASSWORD, "198.51.100.3")).andExpect(status().isAccepted());
        String correct = EmailCapture.codeFor(email);
        String wrong = correct.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 5; i++) {
            account("/cadastro/confirmar", Map.of("email", email, "codigo", wrong)).andExpect(status().isBadRequest());
        }
        account("/cadastro/confirmar", Map.of("email", email, "codigo", correct))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Código inválido"));
    }

    @Test
    void weakPasswordOrInvalidEmailReturn400WithField() throws Exception {
        account("/cadastro", registration(newEmail(), "curta", "198.51.100.4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("senha"));
        account("/cadastro", registration("sem-arroba", PASSWORD, "198.51.100.4"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("email"));
    }

    @Test
    void registrationProfileGoesToAccountAndCanBeChanged() throws Exception {
        String email = newEmail();
        account("/cadastro", registration(email, PASSWORD, "198.51.100.20")).andExpect(status().isAccepted());
        String session = confirmRegistration(email);
        account("/sessao", Map.of("sessao", session))
                .andExpect(jsonPath("$.perfil.nome").value("Maria da Silva"))
                .andExpect(jsonPath("$.perfil.nascimento").value("1990-05-17"))
                .andExpect(jsonPath("$.perfil.uf").value("PE"))
                .andExpect(jsonPath("$.perfil.perfil").value("PESQUISADOR"));

        account("/perfil", Map.of("sessao", session, "nome", "  Maria   da Silva Souza ", "nascimento", "1990-05-17", "uf", "SP", "perfil", "PROFESSOR"))
                .andExpect(status().isNoContent());
        account("/sessao", Map.of("sessao", session))
                .andExpect(jsonPath("$.perfil.nome").value("Maria da Silva Souza"))
                .andExpect(jsonPath("$.perfil.uf").value("SP"))
                .andExpect(jsonPath("$.perfil.perfil").value("PROFESSOR"));
        account("/perfil", Map.of("sessao", session, "nome", "Maria", "nascimento", "1990-05-17", "uf", "SP", "perfil", "PROFESSOR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("nome"));
    }

    @Test
    void invalidRegistrationProfileReturns400WithField() throws Exception {
        var body = new LinkedHashMap<String, Object>(registration(newEmail(), PASSWORD, "198.51.100.21"));
        body.put("uf", "XX");
        account("/cadastro", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("uf"));
        body.put("uf", "RJ");
        body.put("nascimento", "2020-01-01");
        account("/cadastro", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("nascimento"));
        body.remove("perfil");
        body.put("nascimento", "2000-01-01");
        account("/cadastro", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("perfil"));
        body.put("perfil", "OUTRO");
        body.put("aceite", false);
        account("/cadastro", body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("aceite"));
    }

    @Test
    void accountWithoutCurrentAcceptanceSavesProfileOnlyWithAcceptance() throws Exception {
        String email = signUp();
        String session = signIn(email, PASSWORD, "198.51.100.22");
        account("/sessao", Map.of("sessao", session)).andExpect(jsonPath("$.aceitePendente").value(false))
                .andExpect(jsonPath("$.aceiteVersao").value(br.dev.gfmachado.nexopublico.core.rule.PrivacyPolicy.VERSION));
        jdbc.sql("UPDATE conta.usuario SET aceite_versao = NULL, aceite_em = NULL WHERE email = :e").param("e", email).update();
        account("/sessao", Map.of("sessao", session)).andExpect(jsonPath("$.aceitePendente").value(true));
        var profile = new LinkedHashMap<String, Object>(Map.of("sessao", session, "nome", "Maria da Silva", "nascimento", "1990-05-17",
                "uf", "PE", "perfil", "OUTRO"));
        account("/perfil", profile).andExpect(status().isBadRequest()).andExpect(jsonPath("$.erros[0].campo").value("aceite"));
        profile.put("aceite", true);
        account("/perfil", profile).andExpect(status().isNoContent());
        account("/sessao", Map.of("sessao", session)).andExpect(jsonPath("$.aceitePendente").value(false));
    }

    @Test
    void secondCodeWithinAMinuteReturns429() throws Exception {
        String email = newEmail();
        account("/cadastro", registration(email, PASSWORD, "198.51.100.5")).andExpect(status().isAccepted());
        account("/cadastro", registration(email, PASSWORD, "198.51.100.5"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.limite").value("cota"));
    }

    @Test
    void passwordSignInWithoutCodeAndSingleMessage() throws Exception {
        String email = signUp();
        account("/entrada", Map.of("email", email, "senha", "senha errada qualquer", "ip", "198.51.100.6"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
        account("/entrada", Map.of("email", newEmail(), "senha", PASSWORD, "ip", "198.51.100.6"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha incorretos."));
        String body = account("/entrada", Map.of("email", email, "senha", PASSWORD, "ip", "198.51.100.6", "userAgent", "Mozilla/5.0 (X11; Linux) Firefox/140.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andReturn().getResponse().getContentAsString();
        String session = JsonPath.read(body, "$.sessao");
        account("/sessoes", Map.of("sessao", session))
                .andExpect(jsonPath("$[?(@.atual == true)].descricao").value(hasItem("Firefox em Linux")));
    }

    @Test
    void tenWrongPasswordsOnAccountLockFor15Minutes() throws Exception {
        String email = signUp();
        for (int i = 0; i < 10; i++) {
            account("/entrada", Map.of("email", email, "senha", "errada " + i + " xxxxxx", "ip", "198.51.100." + (20 + i)))
                    .andExpect(status().isUnauthorized());
        }
        account("/entrada", Map.of("email", email, "senha", PASSWORD, "ip", "198.51.100.40")).andExpect(status().isTooManyRequests());
    }

    @Test
    void recoveryChangesPasswordAndEndsSessions() throws Exception {
        String email = signUp();
        String session = signIn(email, PASSWORD, "198.51.100.41");
        waitInterval();
        account("/senha/recuperar", Map.of("email", email, "ip", "198.51.100.41")).andExpect(status().isAccepted());
        String code = EmailCapture.codeFor(email);
        String created = "outra senha bem comprida";
        account("/senha/recuperar/confirmar", Map.of("email", email, "codigo", code, "novaSenha", created)).andExpect(status().isNoContent());

        account("/sessao", Map.of("sessao", session)).andExpect(status().isUnauthorized());
        account("/entrada", Map.of("email", email, "senha", PASSWORD, "ip", "198.51.100.42")).andExpect(status().isUnauthorized());
        signIn(email, created, "198.51.100.42");
        // E-mail without an account: same response, nothing sent.
        int before = EmailCapture.SENT.size();
        account("/senha/recuperar", Map.of("email", newEmail(), "ip", "198.51.100.43")).andExpect(status().isAccepted());
        assertThat(EmailCapture.SENT).hasSize(before);
    }

    @Test
    void recoveryChecksCodeBeforePasswordAndRejectedPasswordKeepsCode() throws Exception {
        String email = signUp();
        waitInterval();
        account("/senha/recuperar", Map.of("email", email, "ip", "198.51.100.47")).andExpect(status().isAccepted());
        String code = EmailCapture.codeFor(email);

        // Wrong code: the new password is not even looked at (no breach lookup, no hash).
        account("/senha/recuperar/confirmar", Map.of("email", email, "codigo", "000000", "novaSenha", "curta"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("codigo"));
        // Right code, rejected password: the code is not spent.
        account("/senha/recuperar/confirmar", Map.of("email", email, "codigo", code, "novaSenha", "curta"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("senha"));
        account("/senha/recuperar/confirmar", Map.of("email", email, "codigo", code, "novaSenha", "outra senha bem comprida"))
                .andExpect(status().isNoContent());
    }

    @Test
    void passwordValidationsPerIpAreLimited() throws Exception {
        for (int i = 0; i < 20; i++) {
            account("/cadastro", registration(newEmail(), "curta", "198.51.100.48")).andExpect(status().isBadRequest());
        }
        account("/cadastro", registration(newEmail(), PASSWORD, "198.51.100.48")).andExpect(status().isTooManyRequests());
        account("/cadastro", registration(newEmail(), PASSWORD, "198.51.100.49")).andExpect(status().isAccepted());
    }

    @Test
    void codesPerIpv6NetworkAreLimitedAcrossPrefixes() throws Exception {
        // 60 codes per hour for the /48, spread over distinct /64 prefixes (each well below its own 20).
        for (int i = 0; i < 60; i++) {
            String ip = "2001:db8:77:" + Integer.toHexString(i) + "::1";
            account("/senha/recuperar", Map.of("email", newEmail(), "ip", ip)).andExpect(status().isAccepted());
        }
        account("/senha/recuperar", Map.of("email", newEmail(), "ip", "2001:db8:77:ff::1")).andExpect(status().isTooManyRequests());
        account("/senha/recuperar", Map.of("email", newEmail(), "ip", "2001:db8:78:ff::1")).andExpect(status().isAccepted());
    }

    @Test
    void emailChangeWithCodeToNewAndNoticeToOld() throws Exception {
        String email = signUp();
        String session = signIn(email, PASSWORD, "198.51.100.44");
        String newValue = newEmail();
        account("/email/trocar", Map.of("sessao", session, "senha", "senha incorreta xx", "novoEmail", newValue, "ip", "198.51.100.44"))
                .andExpect(status().isUnauthorized());
        account("/email/trocar", Map.of("sessao", session, "senha", PASSWORD, "novoEmail", newValue, "ip", "198.51.100.44"))
                .andExpect(status().isAccepted());
        account("/email/trocar/confirmar", Map.of("sessao", session, "codigo", EmailCapture.codeFor(newValue))).andExpect(status().isNoContent());

        account("/sessao", Map.of("sessao", session)).andExpect(jsonPath("$.email").value(newValue));
        assertThat(EmailCapture.lastFor(email).orElseThrow().subject()).contains("foi trocado");
    }

    @Test
    void deletionWithCodeErasesAccountAndSessions() throws Exception {
        String email = signUp();
        String session = signIn(email, PASSWORD, "198.51.100.45");
        account("/exportar", Map.of("sessao", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andExpect(jsonPath("$.sessoes.length()").value(2));
        waitInterval();
        account("/excluir", Map.of("sessao", session, "senha", PASSWORD, "ip", "198.51.100.45")).andExpect(status().isAccepted());
        account("/excluir/confirmar", Map.of("sessao", session, "codigo", EmailCapture.codeFor(email))).andExpect(status().isNoContent());

        account("/sessao", Map.of("sessao", session)).andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("SELECT count(*) FROM conta.usuario WHERE lower(email) = lower(:e)").param("e", email)
                .query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM conta.sessao s WHERE NOT EXISTS (SELECT 1 FROM conta.usuario u WHERE u.id = s.usuario_id)")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void signOutAllEndsAllSessions() throws Exception {
        String email = signUp();
        String a = signIn(email, PASSWORD, "198.51.100.46");
        String b = signIn(email, PASSWORD, "198.51.100.46");
        account("/sair", Map.of("sessao", a, "todas", true)).andExpect(status().isNoContent());
        account("/sessao", Map.of("sessao", b)).andExpect(status().isUnauthorized());
    }

    @Test
    void endingOwnSessionInvalidatesItsToken() throws Exception {
        String email = signUp();
        String a = signIn(email, PASSWORD, "198.51.100.50");
        String b = signIn(email, PASSWORD, "198.51.100.50");
        String idB = sessionId(a, b);

        account("/sessoes/encerrar", Map.of("sessao", a, "id", idB)).andExpect(status().isNoContent());

        account("/sessao", Map.of("sessao", b)).andExpect(status().isUnauthorized());
        account("/sessao", Map.of("sessao", a)).andExpect(status().isOk());
        account("/sessoes/encerrar", Map.of("sessao", a, "id", idB)).andExpect(status().isNotFound());
    }

    @Test
    void anotherUsersSessionIsNotFoundAndStaysValid() throws Exception {
        String owner = signIn(signUp(), PASSWORD, "198.51.100.51");
        String other = signIn(signUp(), PASSWORD, "198.51.100.52");
        String idOwner = sessionId(owner, owner);

        account("/sessoes/encerrar", Map.of("sessao", other, "id", idOwner))
                .andExpect(status().isNotFound());

        account("/sessao", Map.of("sessao", owner)).andExpect(status().isOk());
        assertThat(sessionIds(owner)).contains(idOwner);
    }

    @Test
    void malformedSessionIdIsNotFound() throws Exception {
        String session = signIn(signUp(), PASSWORD, "198.51.100.53");
        String id = sessionId(session, session);

        // Uppercase, shorter (a broader prefix) and non-hex ids never reach the prefix search.
        for (String malformed : List.of(id.toUpperCase(), id.substring(0, 6), "zzzzzzzzzzzz", "%%%%%%%%%%%%")) {
            account("/sessoes/encerrar", Map.of("sessao", session, "id", malformed)).andExpect(status().isNotFound());
        }
        account("/sessao", Map.of("sessao", session)).andExpect(status().isOk());
    }

    @Test
    void requiresInternalCredential() throws Exception {
        mvc.perform(post("/interno/conta/sessao").contentType(MediaType.APPLICATION_JSON).content("{\"sessao\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- helpers

    /** Minimum interval between two codes for the same e-mail in the tests (1 s). */
    private static void waitInterval() throws InterruptedException {
        Thread.sleep(1100);
    }

    /** /cadastro body with a valid profile. */
    private static Map<String, Object> registration(String email, String password, String ip) {
        return Map.of("email", email, "senha", password, "ip", ip,
                "nome", "Maria da Silva", "nascimento", "1990-05-17", "uf", "pe", "perfil", "PESQUISADOR", "aceite", true);
    }

    private static String newEmail() {
        return "teste-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    /** Registers and confirms; returns the e-mail. */
    private String signUp() throws Exception {
        String email = newEmail();
        account("/cadastro", registration(email, PASSWORD, "203.0.113." + (Math.abs(email.hashCode()) % 250)))
                .andExpect(status().isAccepted());
        confirmRegistration(email);
        return email;
    }

    private String confirmRegistration(String email) throws Exception {
        String body = account("/cadastro/confirmar", Map.of("email", email, "codigo", EmailCapture.codeFor(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.sessao");
    }

    private String signIn(String email, String password, String ip) throws Exception {
        String body = account("/entrada", Map.of("email", email, "senha", password, "ip", ip))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.sessao");
    }

    /** Displayed ids of the open sessions, as listed with {@code session}. */
    private List<String> sessionIds(String session) throws Exception {
        String body = account("/sessoes", Map.of("sessao", session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$[*].id");
    }

    /** Displayed id of {@code target}, listed with {@code session} (the same account). */
    private String sessionId(String session, String target) throws Exception {
        String body = account("/sessoes", Map.of("sessao", target))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<String> current = JsonPath.read(body, "$[?(@.atual == true)].id");
        assertThat(sessionIds(session)).contains(current.getFirst());
        return current.getFirst();
    }

    private ResultActions account(String path, Map<String, ?> body) throws Exception {
        return mvc.perform(post("/interno/conta" + path).with(httpBasic("frontend", "teste-interno"))
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    /** JSON of simple values (text without quotes or slashes, booleans). */
    private static String json(Map<String, ?> fields) {
        return new LinkedHashMap<>(fields).entrySet().stream()
                .map(e -> "\"" + e.getKey() + "\":" + (e.getValue() instanceof Boolean b ? b.toString() : "\"" + e.getValue() + "\""))
                .collect(Collectors.joining(",", "{", "}"));
    }
}
