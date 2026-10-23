package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.core.rule.ChaveApiGerada;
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
        "nexopublico.limite.cabecalho-ip=X-Real-IP",
        "nexopublico.limite.rajada-chave=6",
        "nexopublico.limite.por-minuto-chave=1"})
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
    void chaveDeApiTemBaldeProprio() throws Exception {
        String chave = chaveNova(false);
        // O IP já sem fichas não impede quem envia a chave; a chave tem a própria capacidade (6).
        esgotar(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.20"));
        for (int i = 0; i < 6; i++) {
            mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.20").header("X-Nexo-Chave", chave)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.21").header("X-Nexo-Chave", chave))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("Esta chave de API")));
    }

    @Test
    void chaveInexistenteOuRevogadaDa401() throws Exception {
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", ChaveApiGerada.gerar().chave()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Chave de API inválida"));
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", chaveNova(true)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sobre/dados").header("X-Real-IP", "10.0.0.22").header("X-Nexo-Chave", "qualquer coisa"))
                .andExpect(status().isUnauthorized());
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

    /** Conta e chave gravadas direto no banco; devolve a chave inteira. */
    private String chaveNova(boolean revogada) {
        long usuario = jdbc.sql("INSERT INTO conta.usuario (email, senha_hash) VALUES (:e, 'x') RETURNING id")
                .param("e", "chave-" + System.nanoTime() + "@exemplo.com").query(Long.class).single();
        ChaveApiGerada.Nova nova = ChaveApiGerada.gerar();
        jdbc.sql("INSERT INTO conta.chave_api (usuario_id, nome, prefixo, hash, revogada_em) VALUES (:u, 'teste', :p, :h, :r)")
                .param("u", usuario).param("p", nova.prefixo()).param("h", nova.hash())
                .param("r", revogada ? java.time.OffsetDateTime.now() : null, java.sql.Types.TIMESTAMP_WITH_TIMEZONE).update();
        return nova.chave();
    }
}
