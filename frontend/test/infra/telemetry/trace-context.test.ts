import { describe, expect, it } from "vitest";
import { nameServerSpan, traceFields } from "~/infra/telemetry/trace-context.server";

describe("trace context without the SDK", () => {
  it("names nothing and adds no trace fields to the logs", () => {
    expect(() => nameServerSpan("/deputados/:id")).not.toThrow();
    expect(traceFields()).toBeUndefined();
  });
});
