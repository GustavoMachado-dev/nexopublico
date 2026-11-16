package br.dev.gfmachado.nexopublico.infrastructure.security;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.rule.GeneratedApiKey;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dedicated context (rate limit enabled and small), so as not to exhaust the other tests' tokens. Each test uses its
 * own IPs, because the buckets last for the whole context.
 */
@TestPropertySource(properties = {
        "nexopublico.limite.habilitado=true",
        "nexopublico.limite.rajada=3",
        "nexopublico.limite.por-minuto=1",
        "nexopublico.limite.cabecalho-ip=X-Real-IP",
        "nexopublico.limite.rajada-chave=6",
        "nexopublico.limite.por-minuto-chave=1"})
class RateLimitIntegrationTest extends IntegrationTest {

    private static final String INTERNAL_PASSWORD = "teste-interno";

    @Test
    void tooManyRequestsReturns429WithRetryAfter() throws Exception {
        exhaust(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.1"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.limite").value("requisicoes"));

        // The limit applies only to /api.
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void eachProxyIpHasOwnBucket() throws Exception {
        exhaust(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.2"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.3")).andExpect(status().isOk());
    }

    @Test
    void siteServerLimitsPerVisitor() throws Exception {
        exhaust(internal("10.0.0.4"));
        mvc.perform(internal("10.0.0.4")).andExpect(status().isTooManyRequests());
        mvc.perform(internal("10.0.0.5")).andExpect(status().isOk());

        // The bucket belongs to the IP: the same visitor, calling the API directly, is already out of tokens.
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.4")).andExpect(status().isTooManyRequests());
    }

    @Test
    void visitorWithoutCredentialIsIgnored() throws Exception {
        exhaust(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.6"));
        mvc.perform(get("/api/sobre/dados")
                        .header("X-Real-IP", "10.0.0.6")
                        .header(RateLimitFilter.VISITOR_HEADER, "10.0.0.7"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void apiKeyHasOwnBucket() throws Exception {
        String key = newKey(false);
        // An IP already out of tokens does not block whoever sends the key; the key has its own capacity (6).
        exhaust(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.20"));
        for (int i = 0; i < 6; i++) {
            mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.20").header("X-Nexo-Chave", key)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.21").header("X-Nexo-Chave", key))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Esta chave de API")));
    }

    @Test
    void missingOrRevokedKeyReturns401() throws Exception {
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", GeneratedApiKey.generate().key()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Chave de API inválida"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", newKey(true)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", "qualquer coisa"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongInternalCredentialReturns401() throws Exception {
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.12")
                        .header(RateLimitFilter.INTERNAL_HEADER, "errada")
                        .header(RateLimitFilter.VISITOR_HEADER, "10.0.0.8"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void siteServerWithoutVisitorHasNoLimit() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/sobre/dados").header(RateLimitFilter.INTERNAL_HEADER, INTERNAL_PASSWORD))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void encodedPathAlsoHasLimit() throws Exception {
        URI encoded = URI.create("/%61pi/sobre/dados");
        exhaust(get(encoded).header("X-Real-IP", "10.0.0.10"));
        mvc.perform(get(encoded).header("X-Real-IP", "10.0.0.10")).andExpect(status().isTooManyRequests());
    }

    @Test
    void ipv6SamePrefix64SharesBucket() throws Exception {
        exhaust(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:1::1"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:1::2")).andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:2::1")).andExpect(status().isOk());
    }

    @Test
    void wrongInternalPasswordSpendsToken() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.11")
                    .header(RateLimitFilter.INTERNAL_HEADER, "errada-" + i)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.11")
                .header(RateLimitFilter.INTERNAL_HEADER, "errada-3")).andExpect(status().isTooManyRequests());
    }

    private MockHttpServletRequestBuilder internal(String visitor) {
        return get("/api/sobre/dados")
                .header(RateLimitFilter.INTERNAL_HEADER, INTERNAL_PASSWORD)
                .header(RateLimitFilter.VISITOR_HEADER, visitor);
    }

    /** Spends the 3 burst tokens. */
    private void exhaust(MockHttpServletRequestBuilder httpRequest) throws Exception {
        for (int i = 0; i < 3; i++) mvc.perform(httpRequest).andExpect(status().isOk());
    }

    /** Account and key written directly to the database; returns the full key. */
    private String newKey(boolean revoked) {
        long user = jdbc.sql("INSERT INTO conta.usuario (email, senha_hash) VALUES (:e, 'x') RETURNING id")
                .param("e", "chave-" + System.nanoTime() + "@exemplo.com").query(Long.class).single();
        GeneratedApiKey.NewEntry created = GeneratedApiKey.generate();
        jdbc.sql("INSERT INTO conta.chave_api (usuario_id, nome, prefixo, hash, revogada_em) VALUES (:u, 'teste', :p, :h, :r)")
                .param("u", user).param("p", created.prefix()).param("h", created.hash())
                .param("r", revoked ? java.time.OffsetDateTime.now() : null, java.sql.Types.TIMESTAMP_WITH_TIMEZONE).update();
        return created.key();
    }
}
