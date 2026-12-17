package br.dev.gfmachado.nexopublico.infrastructure.cache;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

class CloudflareEdgeCacheTest {

    private static final String ZONE = "0123456789abcdef0123456789abcdef";
    private static final EdgeCacheProperties CONFIGURED = new EdgeCacheProperties(ZONE, "secret-token");

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void purgeAsksCloudflareToPurgeTheWholeZone() throws IOException {
        String endpoint = serve(200);

        new CloudflareEdgeCache(CONFIGURED, endpoint).purge();

        assertThat(requests).containsExactly(
            "POST /zones/" + ZONE + "/purge_cache Bearer secret-token {\"purge_everything\":true}"
        );
    }

    @Test
    void refusedPurgeDoesNotThrow() throws IOException {
        String endpoint = serve(403);

        assertThatNoException().isThrownBy(() -> new CloudflareEdgeCache(CONFIGURED, endpoint).purge());
        assertThat(requests).hasSize(1);
    }

    @Test
    void unreachableApiDoesNotThrow() throws IOException {
        String endpoint = serve(200);
        server.stop(0);
        server = null;

        assertThatNoException().isThrownBy(() -> new CloudflareEdgeCache(CONFIGURED, endpoint).purge());
    }

    @Test
    void unexpectedFailureDoesNotThrow() {
        // An address URI.create rejects: the request is never built.
        CloudflareEdgeCache edge = new CloudflareEdgeCache(CONFIGURED, "http://[invalid/");

        assertThatNoException().isThrownBy(edge::purge);
    }

    @Test
    void purgeWithoutConfigurationSendsNothing() throws IOException {
        String endpoint = serve(200);

        new CloudflareEdgeCache(new EdgeCacheProperties(null, null), endpoint).purge();

        assertThat(requests).isEmpty();
    }

    /** Starts a local zones API that records each request and answers with the status; returns its address. */
    private String serve(int status) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/zones/", exchange -> {
            try (exchange; InputStream body = exchange.getRequestBody()) {
                requests.add(
                    exchange.getRequestMethod()
                        + " " + exchange.getRequestURI().getPath()
                        + " " + exchange.getRequestHeaders().getFirst("Authorization")
                        + " " + new String(body.readAllBytes(), StandardCharsets.UTF_8)
                );
                exchange.sendResponseHeaders(status, -1);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/zones/";
    }
}
