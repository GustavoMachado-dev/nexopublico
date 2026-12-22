import { describe, expect, it } from "vitest";
import type { LogLevel } from "~/core/ports/logger";
import { createLogger, loggerSettings, type LoggerOptions } from "~/infra/log/logger.server";

function capture(options: Partial<LoggerOptions> = {}) {
  const lines: { level: LogLevel; line: string }[] = [];
  const logger = createLogger({
    level: "info",
    format: "json",
    clock: () => new Date("2026-11-20T12:00:00.000Z"),
    sink: (level, line) => lines.push({ level, line }),
    ...options,
  });
  return { logger, lines, records: () => lines.map((l) => JSON.parse(l.line)) };
}

describe("createLogger", () => {
  it("writes one JSON record per line with the event and its fields", () => {
    const { logger, records } = capture();
    logger.info("backend.slow_call", { path: "/api/x", ms: 2100 });
    expect(records()).toEqual([
      { ts: "2026-11-20T12:00:00.000Z", level: "info", scope: "app", event: "backend.slow_call", path: "/api/x", ms: 2100 },
    ]);
  });

  it("drops records below the configured level", () => {
    const { logger, lines } = capture({ level: "warn" });
    logger.debug("a");
    logger.info("b");
    logger.warn("c");
    expect(lines.map((l) => l.level)).toEqual(["warn"]);
  });

  it("child loggers add their scope and fields to every record", () => {
    const { logger, records } = capture();
    logger.child("backend", { bulkhead: "visitors" }).warn("backend.saturated", { waiting: 3 });
    expect(records()[0]).toMatchObject({ scope: "backend", bulkhead: "visitors", waiting: 3 });
  });

  it("adds the ambient context (request id) at write time", () => {
    let requestId: string | undefined = "abc12345";
    const { logger, records } = capture({ context: () => (requestId ? { requestId } : undefined) });
    logger.info("first");
    requestId = undefined;
    logger.info("second");
    expect(records().map((r) => r.requestId)).toEqual(["abc12345", undefined]);
  });

  it("serializes errors, with the stack only under error/cause", () => {
    const { logger, records } = capture();
    logger.error("x", { cause: new TypeError("fetch failed"), other: new Error("y") });
    const [record] = records();
    expect(record.cause).toMatchObject({ name: "TypeError", message: "fetch failed" });
    expect(record.cause.stack).toBeTypeOf("string");
    expect(record.other).toEqual({ name: "Error", message: "y" });
  });

  it("still writes a record when a field cannot be serialized", () => {
    const { logger, records } = capture();
    const circular: Record<string, unknown> = {};
    circular.self = circular;
    logger.info("x", { circular });
    expect(records()[0]).toMatchObject({ event: "x", unserializable: true });
  });

  it("text format is one readable line", () => {
    const { logger, lines } = capture({ format: "text" });
    logger.warn("config.site_url_missing", { effect: "no sitemap" });
    expect(lines[0].line).toBe("12:00:00.000 WARN  [app] config.site_url_missing effect=no sitemap");
  });
});

describe("loggerSettings", () => {
  it("reads the level and the format, JSON by default only in production", () => {
    expect(loggerSettings({ NODE_ENV: "production" })).toEqual({ level: "info", format: "json" });
    expect(loggerSettings({})).toEqual({ level: "info", format: "text" });
    expect(loggerSettings({ NEXO_LOG_NIVEL: "debug", NEXO_LOG_FORMATO: "json" })).toEqual({ level: "debug", format: "json" });
    expect(loggerSettings({ NODE_ENV: "production", NEXO_LOG_FORMATO: "texto" }).format).toBe("text");
  });

  it("ignores a level it does not know", () => {
    expect(loggerSettings({ NEXO_LOG_NIVEL: "verbose" }).level).toBe("info");
    expect(loggerSettings({ NEXO_LOG_NIVEL: "toString" }).level).toBe("info");
  });
});
