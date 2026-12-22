package br.dev.gfmachado.nexopublico.infrastructure.observability;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.EventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Privacy of the telemetry (LGPD) and the shape of the traces, with the real tracing stack and an in-memory exporter
 * in place of OTLP. A request carrying everything that must never leave the server (client IPs, user agent, cookie,
 * Authorization, API key, an e-mail in the query string) produces spans and metrics with none of it. The request
 * continues the caller's W3C trace, and SQL spans exist only within requests: the test dataset's data loads, run at
 * startup, leave none.
 */
@AutoConfigureTracing
class TelemetryPrivacyTest extends IntegrationTest {

    /** Spans as they reach the exporter, after PrivateSpanExporter. */
    static final InMemorySpanExporter EXPORTED = InMemorySpanExporter.create();

    /** Trace and span ids of the caller (the site's server), as sent in traceparent. */
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String PARENT_ID = "00f067aa0ba902b7";

    /** Values sent in the request that must not appear anywhere in the telemetry. */
    private static final List<String> SECRETS = List.of(
        "203.0.113.",
        "NavegadorDeTeste",
        "cookie-secreto",
        "token-secreto",
        "chave-secreta",
        "visitante",
        "email="
    );

    @Autowired private SdkTracerProvider tracing;
    @Autowired private MeterRegistry meters;
    @Autowired private ApplicationContext context;
    @Autowired private Environment environment;

    /** Puts the in-memory exporter where the OTLP one would be. */
    @TestConfiguration(proxyBeanMethods = false)
    static class MemoryExporter {

        @Bean
        SpanExporter memorySpanExporter() {
            return EXPORTED;
        }
    }

    @Test
    void requestContinuesTheCallersTraceAndLeavesNothingPrivate() throws Exception {
        mvc.perform(get("/api/deputados?ordenarPor=nome&email=visitante%40exemplo.com.br")
                .header("traceparent", "00-" + TRACE_ID + "-" + PARENT_ID + "-01")
                .header("X-Real-IP", "203.0.113.7")
                .header("X-Forwarded-For", "203.0.113.8")
                .header("CF-Connecting-IP", "203.0.113.9")
                .header("User-Agent", "NavegadorDeTeste/1.0")
                .header("Cookie", "sessao=cookie-secreto")
                .header("Authorization", "Bearer token-secreto")
                .header("X-Nexo-Chave", "chave-secreta"))
            .andExpect(status().isOk());

        List<SpanData> spans = exported();
        SpanData server = (spans.stream()
            .filter(s -> s.getKind() == SpanKind.SERVER && s.getTraceId().equals(TRACE_ID))
            .findFirst()
            .orElseThrow()
        );

        assertThat(server.getParentSpanId()).isEqualTo(PARENT_ID);
        assertThat(server.getAttributes().get(AttributeKey.stringKey("uri"))).isEqualTo("/api/deputados");
        assertThat(server.getAttributes().get(AttributeKey.stringKey("http.url"))).isEqualTo("/api/deputados");
        assertThat(spans)
            .filteredOn(TelemetryPrivacyTest::isSql)
            .extracting(SpanData::getTraceId)
        .contains(TRACE_ID);

        for (SpanData span : spans) {
            assertPrivate(span.getName() + " " + span.getAttributes().asMap() + " " + span.getStatus(), span);
        }

        for (Meter meter : meters.find("http.server.requests").meters()) {
            List<Tag> tags = meter.getId().getTags();
            assertThat(tags).noneMatch(t -> TelemetryPrivacy.forbidden(t.getKey()));
            SECRETS.forEach(secret -> assertThat(tags.toString()).doesNotContain(secret));
        }
    }

    @Test
    void sqlSpansExistOnlyWithinRequests() throws Exception {
        mvc.perform(get("/api/sobre/dados")).andExpect(status().isOk());

        List<SpanData> spans = exported();
        Set<String> requestTraces = (spans.stream()
            .filter(s -> s.getKind() == SpanKind.SERVER)
            .map(SpanData::getTraceId)
            .collect(Collectors.toSet())
        );

        assertThat(spans)
            .filteredOn(TelemetryPrivacyTest::isSql)
            .isNotEmpty()
            .extracting(SpanData::getTraceId)
        .allMatch(requestTraces::contains);
    }

    @Test
    void withoutEndpointNothingIsExported() {
        assertThat(context.getBeanProvider(OtlpHttpSpanExporter.class).getIfAvailable()).isNull();
        assertThat(environment.getProperty(OtlpMetricsExportSwitch.ENABLED)).isEqualTo("false");
    }

    @Test
    void poolAndDataLoadMetricsAreRecorded() {
        assertThat(meters.find("hikaricp.connections.max").gauge()).isNotNull();
        assertThat(meters.find(MicrometerDataLoadMetrics.LOAD)
                .tag("kind", "expenses")
                .tag("outcome", "completed")
                .timer())
            .isNotNull();
    }

    @Test
    void redactionRemovesWhatAnInstrumentationCouldRecord() {
        InMemorySpanExporter memory = InMemorySpanExporter.create();
        SdkTracerProvider provider = (SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(new PrivateSpanExporter(memory)))
            .build()
        );

        Span span = (provider.get("teste")
            .spanBuilder("http get /api/contas")
            .setAttribute("client.address", "203.0.113.7")
            .setAttribute("network.peer.address", "203.0.113.7")
            .setAttribute("user_agent.original", "NavegadorDeTeste/1.0")
            .setAttribute("url.query", "email=visitante@exemplo.com.br")
            .setAttribute("url.full", "https://nexopublico.app.br/api/contas?email=visitante@exemplo.com.br")
            .setAttribute("http.request.header.cookie", "sessao=cookie-secreto")
            .setAttribute("http.request.header.x-nexo-chave", "chave-secreta")
            .setAttribute("jdbc.params[0]", "(visitante@exemplo.com.br)")
            .setAttribute("http.url", "/api/contas?email=visitante@exemplo.com.br")
            .setAttribute("http.status_code", 500L)
            .startSpan()
        );
        span.recordException(new IllegalStateException("Key (email)=(visitante@exemplo.com.br) already exists"));
        span.setStatus(StatusCode.ERROR, "Key (email)=(visitante@exemplo.com.br) already exists");
        span.end();

        SpanData redacted = memory.getFinishedSpanItems().getFirst();
        Map<AttributeKey<?>, Object> attributes = redacted.getAttributes().asMap();
        EventData exception = redacted.getEvents().getFirst();

        assertThat(attributes).containsOnlyKeys(
            AttributeKey.stringKey("http.url"),
            AttributeKey.longKey("http.status_code")
        );
        assertThat(attributes.get(AttributeKey.stringKey("http.url"))).isEqualTo("/api/contas");
        assertThat(redacted.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(redacted.getStatus().getDescription()).isEmpty();
        assertThat(exception.getName()).isEqualTo("exception");
        assertThat(exception.getAttributes().asMap()).containsOnlyKeys(AttributeKey.stringKey("exception.type"));
        provider.close();
    }

    @Test
    void metricFilterDropsForbiddenTags() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        registry.config().meterFilter(new ObservabilityConfig().privateMetricTags());

        registry.counter(
            "teste",
            "uri",
            "/api/deputados",
            "client.address",
            "203.0.113.7",
            "http.request.header.cookie",
            "sessao=cookie-secreto"
        ).increment();

        assertThat(registry.get("teste").counter().getId().getTags()).containsExactly(Tag.of("uri", "/api/deputados"));
    }

    /** Every span finished so far, once the batch processor has handed them to the exporter. */
    private List<SpanData> exported() {
        tracing.forceFlush().join(10, TimeUnit.SECONDS);
        return EXPORTED.getFinishedSpanItems();
    }

    /** Whether the span comes from datasource-micrometer (connection checkout or statement). */
    private static boolean isSql(SpanData span) {
        return span.getAttributes().asMap().keySet().stream().anyMatch(k -> k.getKey().startsWith("jdbc."));
    }

    /** No forbidden attribute and none of the secrets in the span's name, attributes or status. */
    private static void assertPrivate(String description, SpanData span) {
        assertThat(span.getAttributes().asMap().keySet())
            .as(description)
        .noneMatch(k -> TelemetryPrivacy.forbidden(k.getKey()));
        SECRETS.forEach(secret -> assertThat(description).doesNotContain(secret));
    }
}
