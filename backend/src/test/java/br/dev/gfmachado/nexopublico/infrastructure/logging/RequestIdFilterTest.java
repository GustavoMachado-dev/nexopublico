package br.dev.gfmachado.nexopublico.infrastructure.logging;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void keepsTheCallersIdInTheLogContextAndInTheResponse() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        MockHttpServletResponse reply = execute("caddy-0f3a9c2e", seen);

        assertThat(seen.get()).isEqualTo("caddy-0f3a9c2e");
        assertThat(reply.getHeader(RequestIdFilter.HEADER)).isEqualTo("caddy-0f3a9c2e");
    }

    @Test
    void createsAnIdWhenTheHeaderIsMissingOrMalformed() throws Exception {
        AtomicReference<String> missing = new AtomicReference<>();
        AtomicReference<String> malformed = new AtomicReference<>();
        execute(null, missing);
        MockHttpServletResponse reply = execute("<script>alert(1)</script>", malformed);

        assertThat(missing.get()).matches("[0-9a-f-]{36}");
        assertThat(malformed.get()).matches("[0-9a-f-]{36}");
        assertThat(reply.getHeader(RequestIdFilter.HEADER)).isEqualTo(malformed.get());
    }

    @Test
    void clearsTheLogContextAfterTheRequestEvenWhenItFails() {
        FilterChain failing = (request, response) -> {
            throw new IllegalStateException("boom");
        };

        assertThatThrownBy(() -> filter.doFilter(new MockHttpServletRequest("GET", "/api/x"), new MockHttpServletResponse(), failing))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("boom");
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    private MockHttpServletResponse execute(String header, AtomicReference<String> seen) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/partidos");
        if (header != null) request.addHeader(RequestIdFilter.HEADER, header);
        MockHttpServletResponse reply = new MockHttpServletResponse();
        filter.doFilter(request, reply, (req, res) -> seen.set(MDC.get(RequestIdFilter.MDC_KEY)));
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
        return reply;
    }
}
