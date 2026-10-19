package br.dev.gfmachado.nexopublico.infrastructure.cache;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class CacheHttpFilterTest {

    private final CacheHttpFilter filtro = new CacheHttpFilter();

    @Test
    void consultaComSucessoPodeSerGuardadaETemEtag() throws Exception {
        MockHttpServletResponse resposta = executar(get("/api/frentes"), 200, "{\"itens\":[]}");

        assertThat(resposta.getStatus()).isEqualTo(200);
        assertThat(resposta.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.CONSULTAS);
        assertThat(resposta.getHeader("ETag")).startsWith("W/\"");
        assertThat(resposta.getContentAsString()).isEqualTo("{\"itens\":[]}");
    }

    @Test
    void referenciasFicamMaisTempo() throws Exception {
        MockHttpServletResponse resposta = executar(get("/api/referencias"), 200, "{}");

        assertThat(resposta.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.REFERENCIAS);
    }

    @Test
    void etagIgualRespondeNaoModificadoSemCorpo() throws Exception {
        String etag = executar(get("/api/frentes"), 200, "{\"a\":1}").getHeader("ETag");
        MockHttpServletRequest revalidacao = get("/api/frentes");
        revalidacao.addHeader("If-None-Match", etag);

        MockHttpServletResponse resposta = executar(revalidacao, 200, "{\"a\":1}");

        assertThat(resposta.getStatus()).isEqualTo(304);
        assertThat(resposta.getContentLength()).isZero();
        assertThat(resposta.getHeader("ETag")).isEqualTo(etag);
    }

    @Test
    void corpoDiferenteRespondeCompleto() throws Exception {
        String etag = executar(get("/api/frentes"), 200, "{\"a\":1}").getHeader("ETag");
        MockHttpServletRequest revalidacao = get("/api/frentes");
        revalidacao.addHeader("If-None-Match", etag);

        MockHttpServletResponse resposta = executar(revalidacao, 200, "{\"a\":2}");

        assertThat(resposta.getStatus()).isEqualTo(200);
        assertThat(resposta.getContentAsString()).isEqualTo("{\"a\":2}");
    }

    @Test
    void dadoPedidoACamaraNaoEGuardado() throws Exception {
        MockHttpServletResponse resposta = executar(get("/api/proposicoes/1"), 202, "{}");

        assertThat(resposta.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.NAO_GUARDAR);
        assertThat(resposta.getHeader("ETag")).isNull();
    }

    @Test
    void adminNaoEGuardado() throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("POST", "/admin/cargas/cadastros");

        MockHttpServletResponse resposta = executar(pedido, 200, "");

        assertThat(resposta.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.NAO_GUARDAR);
    }

    private static MockHttpServletRequest get(String caminho) {
        return new MockHttpServletRequest("GET", caminho);
    }

    private MockHttpServletResponse executar(MockHttpServletRequest pedido, int status, String corpo) throws Exception {
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        FilterChain cadeia = (req, res) -> {
            ((jakarta.servlet.http.HttpServletResponse) res).setStatus(status);
            res.getOutputStream().write(corpo.getBytes(StandardCharsets.UTF_8));
        };
        filtro.doFilter(pedido, resposta, cadeia);
        return resposta;
    }
}
