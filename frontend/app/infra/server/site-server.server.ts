/**
 * The site's HTTP server: Express serving the client build and handing every other request to React Router, in the
 * order react-router-serve used. It replaces react-router-serve, whose morgan("tiny") wrote every URL, query string
 * included, to stdout; here each request leaves one record through the structured logger, without the query.
 *
 * Runs directly on Node (type stripping), started by start.server.ts after the OpenTelemetry bootstrap: its only
 * value imports are npm packages and relative `.ts` files (the `~/` type imports are erased).
 *
 * @module ~/infra/server/site-server.server
 * @layer infra
 */
import type { Server } from "node:http";
import path from "node:path";
import express, { type Express, type RequestHandler } from "express";
import type { Logger } from "~/core/ports/logger";

/** Fingerprinted bundles: cached for a year, and a missing one is not logged. */
const ASSETS = "/assets/";

/** Polled by the Docker healthcheck every 30 seconds (backend/implantacao/compose.yaml): not logged. */
const HEALTHCHECK = "/robots.txt";

/** Set on the response by the root middleware (infra/request-context.server), which owns the request id. */
const REQUEST_ID_HEADER = "x-request-id";

/** Port of the healthcheck and of Caddy's upstream, used when PORT is unset or invalid. */
const DEFAULT_PORT = 3000;

/** Docker stop sends SIGTERM; Ctrl+C sends SIGINT. */
const STOP_SIGNALS = ["SIGTERM", "SIGINT"] as const;

/** What the site server serves and where it logs. */
export interface SiteAppOptions {
  /** Absolute directory of the client build (the server build's assetsBuildDirectory). */
  clientDirectory: string;
  /** Path or URL the client build is served under (the server build's publicPath). */
  publicPath: string;
  /** Absolute directory of the static files kept next to the build (public/). */
  publicDirectory: string;
  /** React Router's request handler (@react-router/express). */
  handler: RequestHandler;
  /** Destination of the access log. */
  logger: Logger;
}

/**
 * Builds the Express application: the client build's assets, the client build, public/, /.well-known, the access log
 * and React Router, in that order. Static files end their response, so they never reach the access log.
 *
 * @remarks No compression(), which react-router-serve added: Caddy, in front of every replica, already encodes the
 * responses with zstd or gzip (backend/implantacao/Caddyfile, `encode zstd gzip`) and leaves alone what arrives
 * encoded, so compressing here would only spend the replicas' CPU and replace Caddy's zstd with gzip. `npm start`
 * without Caddy serves uncompressed, which is fine locally.
 *
 * No `trust proxy`, as in react-router-serve: X-Forwarded-Proto and X-Forwarded-Host are ignored, so behind Caddy
 * request.url is http:// on the Host header, which react-router.config.ts accounts for.
 */
export function createSiteApp(options: SiteAppOptions): Express {
  const app = express();
  app.disable("x-powered-by");
  const base = expressPath(options.publicPath);
  app.use(path.posix.join(base, "assets"), express.static(path.join(options.clientDirectory, "assets"), { immutable: true, maxAge: "1y" }));
  app.use(base, express.static(options.clientDirectory));
  // Vite copies public/ into the client build, served above: this only reaches files added to public/ after the build.
  app.use(express.static(options.publicDirectory, { maxAge: "1h" }));
  // express.static skips dot directories, so /.well-known needs a mount of its own.
  app.use("/.well-known", express.static(path.join(options.clientDirectory, ".well-known")));
  app.use(accessLog(options.logger));
  app.all("/{*splat}", options.handler);
  return app;
}

/**
 * Middleware that writes one `http.request` record when each response closes, with the method, the path, the status,
 * the duration and the request id; `aborted: true` when the client left before the end. The healthcheck and missing
 * /assets/ files are skipped. With telemetry on, the record also carries the trace_id and span_id of the request's
 * server span: the HTTP instrumentation binds the response's listeners to it.
 *
 * @privacy The path is logged without the query string, which may carry search terms, e-mails or tokens; nothing
 * that identifies the visitor (IP, User-Agent, cookies, other headers) is logged.
 */
export function accessLog(logger: Logger): RequestHandler {
  return (request, response, next) => {
    // request.path is the URL without the query string.
    const { method, path: requestPath } = request;
    if (requestPath.startsWith(ASSETS) || requestPath === HEALTHCHECK) return next();
    const start = performance.now();
    response.once("close", () => {
      const requestId = response.getHeader(REQUEST_ID_HEADER);
      logger.info("http.request", {
        ...(typeof requestId === "string" ? { request_id: requestId } : {}),
        method,
        path: requestPath,
        status: response.statusCode,
        duration_ms: Math.round(performance.now() - start),
        ...(response.writableFinished ? {} : { aborted: true }),
      });
    });
    next();
  };
}

/**
 * Closes the server on SIGTERM or SIGINT, as react-router-serve did: no new connections, the requests in flight end
 * (Node also closes the idle keep-alive connections), and the process exits by itself once register.server.ts has
 * flushed the telemetry on the same signals.
 *
 * @param signals - Source of the signals: the process, or an EventEmitter in tests.
 */
export function closeOnSignals(server: Server, logger: Logger, signals: NodeJS.EventEmitter = process): void {
  for (const signal of STOP_SIGNALS) {
    signals.once(signal, () => {
      logger.info("server.stopping", { signal });
      server.close((error) => {
        if (error) logger.error("server.close_failed", { error });
      });
    });
  }
}

/**
 * Port to listen on.
 *
 * @param value - The PORT variable.
 * @returns PORT when it is a valid port; otherwise 3000. Unlike react-router-serve, a busy port is not swapped for a
 * random free one: the container would run where neither the healthcheck nor Caddy look, so listen fails instead.
 */
export function listenPort(value: string | undefined): number {
  const port = Number(value);
  return value?.trim() && Number.isInteger(port) && port >= 0 && port <= 65_535 ? port : DEFAULT_PORT;
}

/** Path part of the build's publicPath, which may be a full URL (assets on another host). */
function expressPath(publicPath: string): string {
  const pathname = URL.canParse(publicPath) ? new URL(publicPath).pathname : publicPath;
  return pathname.startsWith("/") ? pathname : `/${pathname}`;
}
