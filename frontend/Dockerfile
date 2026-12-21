# Production image of the website. Only package.json and package-lock.json are copied before npm ci: changing the code
# does not reinstall the dependencies, and the npm cache stays outside the image, reused between builds.

FROM node:26.15-alpine3.25 AS dependencias
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

FROM dependencias AS build
# Public address of the site: React Router accepts actions coming from it behind the proxy (react-router.config.ts).
ARG NEXO_SITE_URL
COPY . .
RUN npm run build

FROM node:26.15-alpine3.25
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --omit=dev
COPY --from=build /app/build ./build
ENV NODE_ENV=production
# Unprivileged user of the official image; the copied files stay owned by root and read-only.
USER node
# Node directly, without npm in between: Docker's stop signal reaches the server, which exits at once.
CMD ["node", "node_modules/.bin/react-router-serve", "./build/server/index.js"]
