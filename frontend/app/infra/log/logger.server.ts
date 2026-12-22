/**
 * Structured logger (adapter of the Logger port). One record per line: JSON in production, so the container's log
 * collector can filter by field without a parser of its own; aligned text in development, for reading.
 *
 * Record shape: { ts, level, scope, event, request_id?, trace_id?, span_id?, ...fields }. The request id and the trace
 * identifiers come from the ambient context (infra/request-context.server, infra/telemetry/trace-context.server) at
 * write time, so code that logs does not pass them around.
 *
 * @module ~/infra/log/logger.server
 * @layer infra
 */
import type { LogFields, LogLevel, Logger } from "~/core/ports/logger";

const ORDER: Record<LogLevel, number> = { debug: 10, info: 20, warn: 30, error: 40 };

/** Destination of formatted log lines. */
export type LogSink = (level: LogLevel, line: string) => void;

/** Configuration of a structured logger. */
export interface LoggerOptions {
  level: LogLevel;
  format: "json" | "text";
  /** Fields of the ambient context (request id, trace identifiers), read when each record is written. */
  context?: () => LogFields | undefined;
  /** Destination of the lines; the console by default. Tests pass their own. */
  sink?: LogSink;
  clock?: () => Date;
}

/**
 * Level and format read from the environment, shared by the application's logger (lib/config.server) and the site
 * server's (infra/server/start.server), which runs outside the build.
 *
 * @param env - Process environment, or the variables a test passes.
 * @returns `info` unless NEXO_LOG_NIVEL names a level; JSON in production unless NEXO_LOG_FORMATO is `texto`, text
 * elsewhere unless it is `json`.
 * @env NEXO_LOG_NIVEL
 * @env NEXO_LOG_FORMATO
 * @env NODE_ENV
 */
export function loggerSettings(env: Readonly<Record<string, string | undefined>>): Pick<LoggerOptions, "level" | "format"> {
  const level = env.NEXO_LOG_NIVEL ?? "";
  return {
    level: Object.hasOwn(ORDER, level) ? (level as LogLevel) : "info",
    format: (env.NEXO_LOG_FORMATO ?? (env.NODE_ENV === "production" ? "json" : "texto")) === "json" ? "json" : "text",
  };
}

/** stderr for warn and error, stdout for the rest: the split container runtimes expect. */
export const consoleSink: LogSink = (level, line) => {
  if (level === "error" || level === "warn") console.error(line);
  else console.log(line);
};

/**
 * Creates a structured logger that writes one record per line.
 *
 * @param options - Level, format, ambient context and destination.
 * @param scope - Area recorded in every record (`backend`, `conta`).
 * @param bound - Fields added to every record of this logger and its children.
 * @returns A logger whose children share the same options and destination.
 */
export function createLogger(options: LoggerOptions, scope = "app", bound: LogFields = {}): Logger {
  const minimum = ORDER[options.level];
  const sink = options.sink ?? consoleSink;
  const clock = options.clock ?? (() => new Date());

  const writer =
    (level: LogLevel) =>
    (event: string, fields: LogFields = {}): void => {
      if (ORDER[level] < minimum) return;
      const record = { ts: clock().toISOString(), level, scope, event, ...options.context?.(), ...bound, ...serializable(fields) };
      sink(level, options.format === "json" ? toJson(record) : toText(record));
    };

  return {
    debug: writer("debug"),
    info: writer("info"),
    warn: writer("warn"),
    error: writer("error"),
    child: (childScope, fields = {}) => createLogger(options, childScope, { ...bound, ...fields }),
  };
}

/** Errors become { name, message } (JSON.stringify of an Error is "{}"), with the stack under the keys error and cause. */
function serializable(fields: LogFields): Record<string, unknown> {
  const output: Record<string, unknown> = {};
  for (const [key, value] of Object.entries(fields)) {
    output[key] =
      value instanceof Error
        ? { name: value.name, message: value.message, ...(key === "error" || key === "cause" ? { stack: value.stack } : {}) }
        : value;
  }
  return output;
}

function toJson(record: Record<string, unknown>): string {
  try {
    return JSON.stringify(record);
  } catch {
    // Circular or BigInt field: the record still goes out, without the fields.
    return JSON.stringify({ ts: record.ts, level: record.level, scope: record.scope, event: record.event, unserializable: true });
  }
}

function toText({ ts, level, scope, event, ...fields }: Record<string, unknown>): string {
  const extra = Object.entries(fields)
    .map(([key, value]) => `${key}=${typeof value === "string" ? value : JSON.stringify(value)}`)
    .join(" ");
  return `${String(ts).slice(11, 23)} ${String(level).toUpperCase().padEnd(5)} [${scope}] ${event}${extra ? ` ${extra}` : ""}`;
}
