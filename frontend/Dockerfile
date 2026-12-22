# Production image of the website. Only package.json and package-lock.json are copied before npm ci: changing the code
# does not reinstall the dependencies, and the npm cache stays outside the image, reused between builds.

FROM node:24.24-alpine3.25 AS dependencias
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

FROM dependencias AS build
# Public address of the site: React Router accepts actions coming from it behind the proxy (react-router.config.ts).
ARG NEXO_SITE_URL
COPY . .
RUN npm run build

FROM node:24.24-alpine3.25
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --omit=dev
COPY --from=build /app/build ./build
# OpenTelemetry bootstrap, run by Node itself (type stripping): it must load before the server modules, so it is not
# part of the build. Without OTEL_EXPORTER_OTLP_ENDPOINT it does nothing (app/infra/telemetry/register.server.ts).
COPY app/infra/telemetry/register.server.ts app/infra/telemetry/environment.server.ts app/infra/telemetry/sdk.server.ts app/infra/telemetry/trace-context.server.ts ./telemetry/
# The HTTP server, also run by Node itself and kept in the folders of app/infra, whose relative imports it uses:
# Express serving the build, with an access log without query strings (app/infra/server/site-server.server.ts).
COPY app/infra/log/logger.server.ts ./log/
COPY app/infra/server/site-server.server.ts app/infra/server/start.server.ts ./server/
ENV NODE_ENV=production
# Unprivileged user of the official image; the copied files stay owned by root and read-only.
USER node
# Node directly, without npm in between: Docker's stop signal reaches the server, which exits at once.
CMD ["node", "--import", "./telemetry/register.server.ts", "./server/start.server.ts"]
