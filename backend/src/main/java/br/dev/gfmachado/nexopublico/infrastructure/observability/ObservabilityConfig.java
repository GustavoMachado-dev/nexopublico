package br.dev.gfmachado.nexopublico.infrastructure.observability;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.config.MeterFilter;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationPredicate;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.SpanExporters;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Adjustments to Spring Boot's OpenTelemetry support (traces and metrics over OTLP, configured by the OTEL_*
 * environment variables; application.properties, "Observability"):
 *
 *   SQL spans only within an HTTP request. A data load runs tens of thousands of statements, which would become as
 *   many spans; within a request, the statements explain where its time went.
 *   Every span exporter wrapped in PrivateSpanExporter, and the forbidden tags dropped from every metric
 *   (TelemetryPrivacy).
 */
@Configuration(proxyBeanMethods = false)
public class ObservabilityConfig {

    /** Prefix of the observations of datasource-micrometer (connection checkout and statements). */
    static final String SQL_PREFIX = "jdbc.";

    /** Turns the SQL observations off unless an HTTP request observation is among their ancestors. */
    @Bean
    ObservationPredicate sqlOnlyWithinRequests() {
        return (name, context) -> !name.startsWith(SQL_PREFIX) || withinRequest(context);
    }

    /**
     * The span exporters Boot would use (OTLP when OTEL_EXPORTER_OTLP_ENDPOINT is set, none otherwise), each behind
     * PrivateSpanExporter. Replaces Boot's own list, which backs off when this bean exists.
     */
    @Bean
    SpanExporters privateSpanExporters(ObjectProvider<SpanExporter> exporters) {
        List<PrivateSpanExporter> wrapped = (exporters.orderedStream()
            .map(PrivateSpanExporter::new)
            .toList()
        );
        return SpanExporters.of(wrapped);
    }

    /** Removes the forbidden tags from every meter; the others keep their tags unchanged. */
    @Bean
    MeterFilter privateMetricTags() {
        return new MeterFilter() {

            /** Same meter without the forbidden tags. */
            @Override
            public Meter.Id map(Meter.Id id) {
                List<Tag> kept = (id.getTags()
                    .stream()
                    .filter(tag -> !TelemetryPrivacy.forbidden(tag.getKey()))
                    .toList()
                );
                return kept.size() == id.getTags().size() ? id : id.replaceTags(kept);
            }
        };
    }

    /** Whether one of the observation's ancestors is the observation of an HTTP request being served. */
    static boolean withinRequest(Observation.ContextView context) {
        return (
            Stream.iterate(
                context.getParentObservation(),
                Objects::nonNull,
                parent -> parent.getContextView().getParentObservation()
            )
            .anyMatch(parent -> parent.getContextView() instanceof ServerRequestObservationContext)
        );
    }
}
