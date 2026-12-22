/**
 * Entry of the production server (Dockerfile CMD, `npm start`), in place of react-router-serve: loads React Router's
 * server build (`build/server/index.js`, or the path given as the first argument) and serves it with
 * site-server.server.ts. Node runs it directly, after `--import` of the OpenTelemetry bootstrap
 * (infra/telemetry/register.server.ts), so express and node:http load once the HTTP instrumentation is in place.
 *
 * @env NODE_ENV
 * @env PORT
 * @env HOST
 * @module ~/infra/server/start.server
 * @layer infra
 */
import path from "node:path";
import { pathToFileURL } from "node:url";
import type { ServerBuild } from "react-router";
import { createLogger, loggerSettings } from "../log/logger.server.ts";
import { traceFields } from "../telemetry/trace-context.server.ts";
import { closeOnSignals, createSiteApp, listenPort } from "./site-server.server.ts";

// React picks its production code from NODE_ENV when it first loads, so @react-router/express (which loads React)
// and the build are imported only after it is set: a static import would run before this line.
process.env.NODE_ENV ??= "production";
const { createRequestHandler } = await import("@react-router/express");

const logger = createLogger({ ...loggerSettings(process.env), context: traceFields });
const serverLog = logger.child("server");

const build = (await import(pathToFileURL(path.resolve(process.argv[2] ?? "build/server/index.js")).href)) as ServerBuild;

const app = createSiteApp({
  clientDirectory: path.resolve(build.assetsBuildDirectory),
  publicPath: build.publicPath,
  publicDirectory: path.resolve("public"),
  handler: createRequestHandler({ build, mode: process.env.NODE_ENV }),
  logger: logger.child("http"),
});

const port = listenPort(process.env.PORT);
const host = process.env.HOST || undefined;
const onListen = (error?: Error) => {
  if (error) throw error;
  serverLog.info("server.started", { port, ...(host ? { host } : {}) });
};
const server = host ? app.listen(port, host, onListen) : app.listen(port, onListen);
closeOnSignals(server, serverLog);
