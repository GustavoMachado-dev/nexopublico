package br.dev.gfmachado.nexopublico.infrastructure.observability;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/** The OTLP metrics push stays off unless an endpoint is configured, whatever else says otherwise. */
class OtlpMetricsExportSwitchTest {

    private final OtlpMetricsExportSwitch exportSwitch = new OtlpMetricsExportSwitch();

    @Test
    void withoutEndpointTheMetricsPushIsOff() {
        MockEnvironment environment = new MockEnvironment()
            .withProperty("OTEL_EXPORTER_OTLP_ENDPOINT", "")
            .withProperty(OtlpMetricsExportSwitch.ENABLED, "true");

        exportSwitch.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(OtlpMetricsExportSwitch.ENABLED)).isEqualTo("false");
    }

    @Test
    void withAnEndpointNothingChanges() {
        MockEnvironment general = new MockEnvironment().withProperty("OTEL_EXPORTER_OTLP_ENDPOINT", "http://localhost:4318");
        MockEnvironment metricsOnly = new MockEnvironment().withProperty("OTEL_EXPORTER_OTLP_METRICS_ENDPOINT", "http://localhost:4318/v1/metrics");

        exportSwitch.postProcessEnvironment(general, null);
        exportSwitch.postProcessEnvironment(metricsOnly, null);

        assertThat(general.getPropertySources().contains(OtlpMetricsExportSwitch.SOURCE)).isFalse();
        assertThat(metricsOnly.getPropertySources().contains(OtlpMetricsExportSwitch.SOURCE)).isFalse();
    }
}
