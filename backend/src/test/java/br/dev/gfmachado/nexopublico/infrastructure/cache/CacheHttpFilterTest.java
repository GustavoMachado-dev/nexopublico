package br.dev.gfmachado.nexopublico.infrastructure.cache;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class CacheHttpFilterTest {

    private final CacheHttpFilter filter = new CacheHttpFilter();

    @Test
    void successfulQueryIsCacheableAndHasEtag() throws Exception {
        MockHttpServletResponse reply = execute(get("/api/frentes"), 200, "{\"itens\":[]}");

        assertThat(reply.getStatus()).isEqualTo(200);
        assertThat(reply.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.QUERIES);
        assertThat(reply.getHeader("ETag")).startsWith("W/\"");
        assertThat(reply.getContentAsString()).isEqualTo("{\"itens\":[]}");
    }

    @Test
    void referencesAreKeptLonger() throws Exception {
        MockHttpServletResponse reply = execute(get("/api/referencias"), 200, "{}");

        assertThat(reply.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.REFERENCES);
    }

    @Test
    void sameEtagRespondsNotModifiedWithoutBody() throws Exception {
        String etag = execute(get("/api/frentes"), 200, "{\"a\":1}").getHeader("ETag");
        MockHttpServletRequest revalidation = get("/api/frentes");
        revalidation.addHeader("If-None-Match", etag);

        MockHttpServletResponse reply = execute(revalidation, 200, "{\"a\":1}");

        assertThat(reply.getStatus()).isEqualTo(304);
        assertThat(reply.getContentLength()).isZero();
        assertThat(reply.getHeader("ETag")).isEqualTo(etag);
    }

    @Test
    void differentBodyRespondsInFull() throws Exception {
        String etag = execute(get("/api/frentes"), 200, "{\"a\":1}").getHeader("ETag");
        MockHttpServletRequest revalidation = get("/api/frentes");
        revalidation.addHeader("If-None-Match", etag);

        MockHttpServletResponse reply = execute(revalidation, 200, "{\"a\":2}");

        assertThat(reply.getStatus()).isEqualTo(200);
        assertThat(reply.getContentAsString()).isEqualTo("{\"a\":2}");
    }

    @Test
    void dataRequestedFromChamberIsNotStored() throws Exception {
        MockHttpServletResponse reply = execute(get("/api/proposicoes/1"), 202, "{}");

        assertThat(reply.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.DO_NOT_STORE);
        assertThat(reply.getHeader("ETag")).isNull();
    }

    @Test
    void adminIsNotStored() throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("POST", "/admin/cargas/cadastros");

        MockHttpServletResponse reply = execute(pedido, 200, "");

        assertThat(reply.getHeader("Cache-Control")).isEqualTo(CacheHttpFilter.DO_NOT_STORE);
    }

    private static MockHttpServletRequest get(String caminho) {
        return new MockHttpServletRequest("GET", caminho);
    }

    private MockHttpServletResponse execute(MockHttpServletRequest pedido, int status, String body) throws Exception {
        MockHttpServletResponse reply = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> {
            ((jakarta.servlet.http.HttpServletResponse) res).setStatus(status);
            res.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        };
        filter.doFilter(pedido, reply, chain);
        return reply;
    }
}
