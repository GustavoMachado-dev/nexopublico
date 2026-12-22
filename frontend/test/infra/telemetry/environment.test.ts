import { describe, expect, it } from "vitest";
import { telemetryEnabled } from "~/infra/telemetry/environment.server";

describe("telemetryEnabled", () => {
  it("is on only with an OTLP endpoint and the SDK not disabled", () => {
    expect(telemetryEnabled({ OTEL_EXPORTER_OTLP_ENDPOINT: "http://localhost:4318" })).toBe(true);
    expect(telemetryEnabled({})).toBe(false);
    expect(telemetryEnabled({ OTEL_EXPORTER_OTLP_ENDPOINT: "  " })).toBe(false);
    expect(telemetryEnabled({ OTEL_EXPORTER_OTLP_ENDPOINT: "http://localhost:4318", OTEL_SDK_DISABLED: "TRUE" })).toBe(false);
  });
});
