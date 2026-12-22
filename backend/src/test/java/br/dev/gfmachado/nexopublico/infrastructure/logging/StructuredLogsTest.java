package br.dev.gfmachado.nexopublico.infrastructure.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Production log lines (LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs, set in compose.yaml), written with the application's
 * own properties: JSON with the trace, span and request ids under the names agreed with the site's server.
 */
class StructuredLogsTest {

    @Test
    void jsonLineCarriesTheTraceSpanAndRequestIds() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));
        LoggerContext logback = new LoggerContext();
        logback.putObject(Environment.class.getName(), environment);

        StructuredLogEncoder encoder = new StructuredLogEncoder();
        encoder.setContext(logback);
        encoder.setFormat("ecs");
        encoder.start();

        LoggingEvent event = new LoggingEvent();
        event.setInstant(Instant.parse("2026-12-21T12:00:00Z"));
        event.setLevel(Level.INFO);
        event.setLoggerName("br.dev.gfmachado.nexopublico.Teste");
        event.setThreadName("http-nio-8080-exec-1");
        event.setMessage("Linha de teste");
        event.setMDCPropertyMap(Map.of(
            "traceId", "4bf92f3577b34da6a3ce929d0e0e4736",
            "spanId", "00f067aa0ba902b7",
            "requestId", "caddy-0f3a9c2e"
        ));

        String line = new String(encoder.encode(event), StandardCharsets.UTF_8);

        assertThat(line)
            .startsWith("{")
            .contains("\"message\":\"Linha de teste\"")
            .contains("\"trace_id\":\"4bf92f3577b34da6a3ce929d0e0e4736\"")
            .contains("\"span_id\":\"00f067aa0ba902b7\"")
            .contains("\"request_id\":\"caddy-0f3a9c2e\"")
        .doesNotContain("traceId", "spanId", "requestId");
    }
}
