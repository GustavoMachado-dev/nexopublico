/**
 * Contract of the application log (Clean Architecture: an outbound port). Modules log through it; infra/log decides
 * the format (JSON lines in production) and the destination.
 *
 * @module ~/core/ports/logger
 * @layer core
 */

/** Severity of a record; records below the configured level are not written. */
export type LogLevel = "debug" | "info" | "warn" | "error";

/** Fields of a log record: values of the event, never personal data. */
export type LogFields = Readonly<Record<string, unknown>>;

/**
 * A record is a stable event name in `domain.what_happened` form ("backend.call_failed") plus fields, never a
 * sentence with values interpolated into it: that way records can be counted, filtered and alerted on.
 *
 * Fields never carry personal data (IP, e-mail, User-Agent, session tokens, search text): the Privacy Policy
 * promises that visitors are not identified, and logs are no exception.
 */
export interface Logger {
  debug(event: string, fields?: LogFields): void;
  info(event: string, fields?: LogFields): void;
  warn(event: string, fields?: LogFields): void;
  error(event: string, fields?: LogFields): void;
  /** Same destination, with a scope ("backend", "conta") and fields added to every record. */
  child(scope: string, fields?: LogFields): Logger;
}
