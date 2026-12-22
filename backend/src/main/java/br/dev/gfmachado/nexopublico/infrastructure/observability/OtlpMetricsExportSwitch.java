package br.dev.gfmachado.nexopublico.infrastructure.observability;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * Turns off the OTLP metrics push when no endpoint is configured. Traces already behave this way (Boot creates no
 * span exporter without one), but the metrics registry is on by default and, without an address, posts every minute
 * to http://localhost:4318: in development, in CI and in tests it would keep trying to connect.
 *
 * With OTEL_EXPORTER_OTLP_ENDPOINT (or the metrics-only variable, or the Boot property) set, nothing changes. Without
 * it, the switch wins over everything else, OTEL_METRICS_EXPORTER included: no endpoint means nothing is sent.
 * Registered in META-INF/spring.factories, since it must run before the application context exists.
 */
public class OtlpMetricsExportSwitch implements EnvironmentPostProcessor {

    /** Boot property that turns the OTLP metrics registry on and off. */
    static final String ENABLED = "management.otlp.metrics.export.enabled";

    /** Name of the property source this switch adds. */
    static final String SOURCE = "otlpMetricsWithoutEndpoint";

    /** Any of these, set, gives the metrics an address to go to. */
    static final List<String> ENDPOINTS = List.of(
        "OTEL_EXPORTER_OTLP_METRICS_ENDPOINT",
        "OTEL_EXPORTER_OTLP_ENDPOINT",
        "management.otlp.metrics.export.url"
    );

    /** Adds enabled=false, ahead of every other source, when no endpoint is set. */
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean hasEndpoint = (ENDPOINTS.stream()
            .map(environment::getProperty)
            .anyMatch(StringUtils::hasText)
        );

        if (hasEndpoint) {
            return;
        }

        environment.getPropertySources().addFirst(new MapPropertySource(SOURCE, Map.of(ENABLED, "false")));
    }
}
