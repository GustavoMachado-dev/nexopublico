# Imagem de produção do site. Só package.json e package-lock.json entram antes do npm ci: mudar o código não
# reinstala as dependências, e o cache do npm fica fora da imagem, reaproveitado entre builds.

FROM node:24.24-alpine3.25 AS dependencias
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci

FROM dependencias AS build
# Endereço público do site: o React Router aceita as actions vindas dele atrás do proxy (react-router.config.ts).
ARG NEXO_SITE_URL
COPY . .
RUN npm run build

FROM node:24.24-alpine3.25
WORKDIR /app
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --omit=dev
COPY --from=build /app/build ./build
ENV NODE_ENV=production
# Usuário sem privilégios da imagem oficial; os arquivos copiados continuam de root e só para leitura.
USER node
# Node direto, sem o npm no meio: o sinal de parada do Docker chega ao servidor, que encerra na hora.
CMD ["node", "node_modules/.bin/react-router-serve", "./build/server/index.js"]
