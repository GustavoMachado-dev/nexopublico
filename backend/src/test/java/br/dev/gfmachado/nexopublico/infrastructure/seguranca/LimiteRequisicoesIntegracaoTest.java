package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contexto próprio (limite ligado e pequeno), para não esgotar as fichas dos outros testes. Cada teste usa IPs
 * próprios, porque os baldes duram o contexto inteiro.
 */
@TestPropertySource(properties = {
        "nexopublico.limite.habilitado=true",
        "nexopublico.limite.rajada=3",
        "nexopublico.limite.por-minuto=1",
        "nexopublico.limite.cabecalho-ip=X-Real-IP"})
class LimiteRequisicoesIntegracaoTest extends IntegracaoTest {

    private static final String SENHA_INTERNA = "teste-interno";

    @Test
    void excessoDeRequisicoesDa429ComRetryAfter() throws Exception {
        esgotar(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.1"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.limite").value("requisicoes"));

        // O limite vale só para /api.
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void cadaIpDoProxyTemOProprioBalde() throws Exception {
        esgotar(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.2"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.3")).andExpect(status().isOk());
    }

    @Test
    void servidorDoSiteLimitaPorVisitante() throws Exception {
        esgotar(interna("10.0.0.4"));
        mvc.perform(interna("10.0.0.4")).andExpect(status().isTooManyRequests());
        mvc.perform(interna("10.0.0.5")).andExpect(status().isOk());

        // O balde é o do IP: o mesmo visitante, chamando a API direto, já está sem fichas.
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.4")).andExpect(status().isTooManyRequests());
    }

    @Test
    void visitanteSemCredencialEhIgnorado() throws Exception {
        esgotar(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.6"));
        mvc.perform(get("/api/sobre/dados")
                        .header("X-Real-IP", "10.0.0.6")
                        .header(LimiteRequisicoesFilter.CABECALHO_VISITANTE, "10.0.0.7"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void credencialInternaErradaDa401() throws Exception {
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.12")
                        .header(LimiteRequisicoesFilter.CABECALHO_INTERNO, "errada")
                        .header(LimiteRequisicoesFilter.CABECALHO_VISITANTE, "10.0.0.8"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void servidorDoSiteSemVisitanteNaoTemLimite() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/sobre/dados").header(LimiteRequisicoesFilter.CABECALHO_INTERNO, SENHA_INTERNA))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void caminhoCodificadoTambemTemLimite() throws Exception {
        URI codificado = URI.create("/%61pi/sobre/dados");
        esgotar(get(codificado).header("X-Real-IP", "10.0.0.10"));
        mvc.perform(get(codificado).header("X-Real-IP", "10.0.0.10")).andExpect(status().isTooManyRequests());
    }

    @Test
    void ipv6DoMesmoPrefixo64DivideOBalde() throws Exception {
        esgotar(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:1::1"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:1::2")).andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "2001:db8:a:2::1")).andExpect(status().isOk());
    }

    @Test
    void senhaInternaErradaGastaFicha() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.11")
                    .header(LimiteRequisicoesFilter.CABECALHO_INTERNO, "errada-" + i)).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.11")
                .header(LimiteRequisicoesFilter.CABECALHO_INTERNO, "errada-3")).andExpect(status().isTooManyRequests());
    }

    private MockHttpServletRequestBuilder interna(String visitante) {
        return get("/api/sobre/dados")
                .header(LimiteRequisicoesFilter.CABECALHO_INTERNO, SENHA_INTERNA)
                .header(LimiteRequisicoesFilter.CABECALHO_VISITANTE, visitante);
    }

    /** Gasta as 3 fichas da rajada. */
    private void esgotar(MockHttpServletRequestBuilder requisicao) throws Exception {
        for (int i = 0; i < 3; i++) mvc.perform(requisicao).andExpect(status().isOk());
    }
}
