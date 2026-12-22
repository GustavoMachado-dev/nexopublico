# NexoPúblico — frontend

Site do NexoPúblico em React Router 8 com renderização no servidor. Lê só a API do próprio projeto
([`backend/`](../backend)); nenhuma página busca dados direto na Câmara. A arquitetura do backend e as especificações
estão em [`backend/docs/`](../backend/docs).

**No ar:** https://nexopublico.app.br

## Como rodar

Requer o Node 24 (o mesmo do `Dockerfile`) e o backend em http://localhost:8080.

```sh
npm ci
npm run dev
```

O site sobe em http://localhost:5173. No Windows, `dev.ps1` sobe o servidor com as páginas de conta ligadas; use-o
junto com o `dev.ps1` do backend (os dois usam o mesmo `NEXO_INTERNO_SENHA`).

## Estrutura

```
app/
├── routes/       Páginas (componente + loader). Rotas aninhadas são pastas com layout.tsx; nenhum arquivo
│                 com ponto no nome. routes/embed/: gráficos para outros sites (/incorporar), sem cabeçalho e rodapé.
├── resources/    Rotas de recurso: devolvem um arquivo, sem página (robots.txt, sitemap, imagens de prévia,
│                 feeds Atom, aviso de visita, exportação da conta). Registradas em routes.ts como as páginas.
├── redirects/    Endereços antigos que mudaram: só um redirecionamento 301, sem página.
├── components/   Componentes por domínio (deputy.tsx, table.tsx, filters.tsx...).
├── core/         Contratos (ports/: BackendGateway, Logger) e primitivas puras (concurrency/: Semaphore,
│                 ExpiringPromiseCache; singleton.ts). Não importa nada de fora de core/ (verificado pelo lint).
├── infra/        Adaptadores: gateway HTTP do backend com bulkheads, logger estruturado, contexto da requisição
│                 (X-Request-Id), telemetria (telemetry/: OpenTelemetry), o servidor HTTP de produção (server/) e
│                 container.server.ts, a raiz de composição com os singletons do processo.
├── lib/          Funções e hooks sem interface. *.server.ts só roda no servidor.
├── server/       Casos de uso por domínio (*.server.ts): dependem só do contrato BackendGateway.
└── types/        Tipos das respostas da API, por domínio.
```

## Convenções

- **Estrutura da página:** barra lateral (a partir de lg) e cabeçalho com menu abaixo disso (`components/layout.tsx`);
  cada página abre com a barra da página, trilha e ações (`PageBar`, gerada por `PageTitle`). O conteúdo usa a
  grade de 12 colunas com blocos de 3, 6, 9 ou 12 (`grid-12`, `s3`, `s6`, `s9`, `s12` em `app.css`) e espaçamento de
  12, 24 e 36 px (3, 6 e 9 na escala do Tailwind): 12 dentro dos componentes, 24 entre blocos e dentro dos cartões, 36
  nas margens. Linhas de três cartões são 3 + 3 + 6; filtros ao lado dos resultados, 3 + 9.
- **Gráficos de comparação:** `components/comparison.tsx` (régua, pontos por grupo, distribuição, mapa por UF,
  minigráfico). Paleta validada em `app.css` (`--color-series-*`, `--color-vote-*`); mapas de calor e mapa por UF com a
  escala verde → amarelo → vermelho de `lib/colors.ts`, sempre com o valor escrito; escala que não começa em zero é dita
  no subtítulo; toda marca tem dica com o valor.

- **Metadados da página:** toda página usa `PageMeta` (`components/sharing.tsx`) em vez de
  `<title>` e `<meta>` soltos. Ele acrescenta "— NexoPúblico", a descrição, o endereço canônico (sem
  parâmetros) ou `noindex`, a prévia de compartilhamento (Open Graph) e o feed da página.
- **Citação:** páginas com dados terminam com `HowToCite` (`components/citation.tsx`), que recebe os conjuntos
  da Câmara usados (`SOURCES`, `lib/citation.ts`) e os valores efetivos dos parâmetros.
- **Exports comuns das rotas:** `export { ErrorBoundary, shouldRevalidate } from "~/lib/route";`.
- **Listagens e filtros:** `ListingSection`/`PaginatedTable` (`components/table.tsx`) e os campos de
  `components/filters.tsx`. Os filtros são formulários GET e funcionam sem JavaScript.
- **Link permanente:** `permalink` (`lib/permalink.ts`) junta os parâmetros da URL aos valores
  efetivos que a página usou no lugar dos ausentes (legislatura atual, ano mais recente).
- **Contas:** `lib/account.server.ts`. O token da sessão fica no cookie `__Host-nexo_sessao` (HttpOnly, Secure,
  SameSite=Lax) e só o servidor do site o envia ao backend (`/interno/conta/*`). Toda action de conta chama
  `requireSameOrigin` (Origin contra `NEXO_SITE_URL`); páginas com sessão saem com `Cache-Control: private, no-store`.
  Os formulários são `<Form method="post">` e funcionam sem JavaScript: a action devolve a próxima etapa ou o erro.
- **Seguir:** `FollowButton` (`components/account.tsx`) posta em `/seguir` e volta à página. Em páginas
  sem cache no navegador, o loader passa o estado com `isFollowing`; nas que usam `withCache`, o botão consulta
  `/conta/seguimentos` (o estado é pessoal e não pode ir para o cache da aba). As novidades de cada item aparecem
  em `/conta/seguindo` (últimos 30 dias), com o título do parlamentar pelo sexo publicado pela Câmara
  (`deputyTitle`, neutro quando falta).
- **Termos de uso e Política de privacidade:** `routes/terms.tsx` e `routes/privacy.tsx`, montados com
  `components/legal-document.tsx`. Ao mudar o texto, mudar a versão em `lib/terms.ts` e em
  `PrivacyPolicy.VERSION` no backend; fundamentação e procedimento em `backend/docs/conformidade-legal.md`.
- **Chamadas à API:** sempre pelo `backend` de `infra/container.server.ts`, tipado pelo contrato `BackendGateway`
  (`core/ports/backend.ts`): `backend.get` (em nome do visitante, sujeita ao limite por IP da API),
  `backend.getShared` (compartilhada entre visitantes, em memória por alguns minutos, com chamadas simultâneas
  iguais unidas numa só), `backend.internal.*` (`/interno`) e `backend.admin.*` (painel). Cada tipo de chamada tem
  seu semáforo (bulkhead): sem vaga a tempo, a página responde 503 com `Retry-After`; a contagem de visitas e
  acessos (`internal.notify`) é descartada em vez de esperar. Os casos de uso recebem um `Caller` (sinal de
  cancelamento e cabeçalhos), que o `request` do loader já satisfaz.
- **Logs:** pelo `logger` de `infra/container.server.ts` (contrato `Logger`), nunca `console.*` (verificado pelo
  lint). Evento estável no formato `dominio.o_que_aconteceu` mais campos, sem dados pessoais; uma linha JSON por
  registro em produção, com o `request_id` da requisição e, com a telemetria ligada, o `trace_id` e o `span_id`. O
  mesmo id volta na resposta (`X-Request-Id`) e vai ao backend em toda chamada. O servidor HTTP escreve um registro
  `http.request` por requisição (método, caminho sem a query string, status, duração em ms e `request_id`), nunca IP,
  User-Agent, cookies, cabeçalhos ou query string; arquivos estáticos, `/assets/` e o healthcheck (`/robots.txt`)
  ficam de fora.
- **Telemetria (OpenTelemetry):** `infra/telemetry/`. O `Dockerfile` carrega `register.server.ts` com
  `node --import` antes do servidor; sem `OTEL_EXPORTER_OTLP_ENDPOINT` nada é carregado nem exportado. Traces (span de
  servidor com o nome do template da rota, dado pelo middleware da raiz, e span de cada `fetch` ao backend, que leva o
  `traceparent` W3C) e métricas (duração das requisições por rota, método e status; chamadas ao backend; event loop,
  heap e GC do Node) saem por OTLP. Nenhum span leva IP, User-Agent, cabeçalhos, cookies nem query string
  (`PrivacySpanProcessor`, testado em `test/infra/telemetry/sdk.test.ts`).
- **Código:** props de componentes e hooks em `interface XxxProps`, declarada acima do JSDoc do componente (nunca
  um tipo inline na assinatura); desestruturação e objetos sem repetir o nome (`{ title }`, não `{ title: title }`);
  linha em branco antes do `return` do componente. As duas primeiras regras são verificadas pelo `npm run lint`.
  Ressalvas que se repetem entre métricas e páginas ficam em `SHARED_CAVEATS` (`lib/metrics.ts`).
- **Comentários e documentação (NexoDoc):** só `//` na linha acima do código e `/** */` acima da declaração; todo
  módulo abre com um doc com `@module`, `@layer` e, nas rotas, `@route`; todo export tem resumo; funções que chamam
  o backend declaram `@endpoint`, conferido contra o código. Padrão completo em [`docs/padrao-documentacao.md`](docs/padrao-documentacao.md),
  verificado pelo plugin local `tools/eslint-plugin-nexodoc.mjs` (`npm run lint -- --fix` corrige a forma).

## Comandos

| Comando                                   | Uso                                                      |
| ----------------------------------------- | -------------------------------------------------------- |
| `npm run dev`                             | Servidor de desenvolvimento                              |
| `npm run build` / `npm start`             | Build de produção e servidor                             |
| `npm run typecheck`                       | Tipos das rotas e `tsc`                                  |
| `npm run lint`                            | ESLint (correção, imports entre camadas e NexoDoc)       |
| `npm run format:check` / `npm run format` | Prettier                                                 |
| `npm test`                                | Testes unitários em `test/`, que espelha `app/` (Vitest) |

## Variáveis de ambiente

Lidas em `app/lib/config.server.ts`. Em produção, os valores vêm de `backend/implantacao/compose.yaml` e do
`.env` do servidor.

| Variável                                                        | Uso                                                                                                                                                                                                                  | Padrão                                          |
| --------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------- |
| `NEXO_API_URL`                                                  | Endereço interno da API                                                                                                                                                                                              | `http://localhost:8080`                         |
| `NEXO_API_PUBLICA_URL`                                          | Endereço público da API (links do Swagger)                                                                                                                                                                           | `NEXO_API_URL`                                  |
| `NEXO_SITE_URL`                                                 | Endereço público do site: canônico, prévias, sitemap, feeds, citações                                                                                                                                                | sem: essas partes ficam de fora                 |
| `NEXO_CABECALHO_IP`                                             | Cabeçalho com o IP do visitante, escrito pelo proxy (ex.: `X-Real-IP`)                                                                                                                                               | sem: IP desconhecido, sem limites por visitante |
| `NEXO_INTERNO_USUARIO` / `NEXO_INTERNO_SENHA`                   | Credencial dos endpoints `/interno` (visitas) e do limite por visitante na API                                                                                                                                       | `frontend` / sem: visitas não contadas          |
| `NEXO_LIMITE_PAGINAS_POR_MINUTO` / `NEXO_LIMITE_PAGINAS_RAJADA` | Limite de páginas por IP                                                                                                                                                                                             | `60` / `30`                                     |
| `NEXO_API_TIMEOUT_MS`                                           | Tempo máximo de uma chamada à API                                                                                                                                                                                    | `20000`                                         |
| `NEXO_API_CONCORRENCIA`                                         | Chamadas de visitantes à API ao mesmo tempo (bulkhead); as demais áreas derivam dele ou são fixas                                                                                                                    | `16`                                            |
| `NEXO_API_ESPERA_MS`                                            | Espera máxima por uma vaga no bulkhead antes de responder 503                                                                                                                                                        | `10000`                                         |
| `NEXO_LOG_NIVEL`                                                | Nível mínimo do log: `debug`, `info`, `warn` ou `error`                                                                                                                                                              | `info`                                          |
| `NEXO_LOG_FORMATO`                                              | `json` (uma linha por registro) ou `texto`                                                                                                                                                                           | `json` em produção, `texto` fora dela           |
| `PORT` / `HOST`                                                 | Porta e interface em que o servidor do site escuta. Lidas em `infra/server/`, não em `config.server.ts`                                                                                                              | `3000` / todas as interfaces                    |
| `NEXO_REPOSITORIO_URL`                                          | Link do repositório no rodapé                                                                                                                                                                                        | sem: link oculto                                |
| `NEXO_EMAIL_PRIVACIDADE`                                        | Contato de privacidade nos Termos de uso e na Política de privacidade                                                                                                                                                | `privacidade@nexopublico.app.br`                |
| `NEXO_CONTAS`                                                   | `true` liga as páginas de conta (`/entrar`, `/cadastro`, `/conta`...); exige `NEXO_INTERNO_SENHA`, as contas ligadas no backend e, em produção, `NEXO_SITE_URL`                                                      | `false`: as páginas respondem 404               |
| `NEXO_PAINEL_SENHA`                                             | Liga o painel de administração isolado (`/painel`), por onde o admin dispara e acompanha as cargas de dados. Mínimo de 20 caracteres (mais curta, o servidor não sobe); exige também a credencial de `/admin` abaixo | sem: `/painel` responde 404                     |
| `NEXO_ADMIN_SENHA`                                              | Senha de `/admin` do backend (o mesmo valor do `NEXO_ADMIN_PASSWORD` do backend), com que o servidor do site chama as cargas pela rede interna. Aceita `NEXO_ADMIN_PASSWORD` no lugar                                | sem: `/painel` desligado                        |
| `NEXO_ADMIN_USUARIO`                                            | Usuário de `/admin` do backend. Aceita `NEXO_ADMIN_USER` no lugar                                                                                                                                                    | `admin`                                         |
| `NEXO_TURNSTILE_CHAVE` / `NEXO_TURNSTILE_SEGREDO`               | Cloudflare Turnstile no cadastro e na recuperação de senha; liga só com as duas                                                                                                                                      | sem: formulários sem Turnstile                  |
| `NEXO_CACHE_BORDA`                                              | Segundos que o Cloudflare pode guardar cada página pública (`s-maxage`); ligado, o navegador avisa as visitas                                                                                                        | `0`: desligado                                  |
| `OTEL_EXPORTER_OTLP_ENDPOINT`                                   | Endereço base do coletor OTLP (http/protobuf), ex.: `http://localhost:4318`. Lida em `infra/telemetry/`, não em `config.server.ts`                                                                                   | sem: telemetria desligada                       |
| `OTEL_EXPORTER_OTLP_HEADERS`                                    | Cabeçalhos do coletor, ex.: `Authorization=Basic …` do Grafana Cloud                                                                                                                                                 | sem cabeçalhos                                  |
| `OTEL_SERVICE_NAME` / `OTEL_RESOURCE_ATTRIBUTES`                | Nome do serviço e atributos do recurso (ex.: `deployment.environment=production`)                                                                                                                                    | `nexopublico-frontend` / nenhum                 |
| `OTEL_TRACES_SAMPLER` / `OTEL_TRACES_SAMPLER_ARG`               | Amostragem dos traces, ex.: `parentbased_traceidratio` com `0.2`                                                                                                                                                     | `parentbased_always_on`                         |
| `OTEL_METRIC_EXPORT_INTERVAL`                                   | Intervalo de envio das métricas, em ms                                                                                                                                                                               | `60000`                                         |

`NEXO_PAINEL_IPS` não é lida aqui: o Caddy (`backend/implantacao/Caddyfile`) só deixa os IPs dela chegarem a `/painel`.

## Painel de administração (`/painel`)

Área isolada (sem a moldura do site, `noindex`, sem cache, cookie próprio `__Host-nexo_painel`) por onde o admin
enfileira cargas de dados da Câmara de qualquer tipo que a aplicação consome (cadastros, ano completo, proposições,
eventos, votações, despesas, resumos), por ano ou por intervalo de anos (uma tarefa por ano). O backend roda uma
tarefa de cada vez; a página mostra o progresso de cada etapa, cancela as pendentes e guarda o histórico. O navegador
nunca fala com o `/admin` do backend: só o servidor do site, pela rede interna (`/admin/cargas/fila`). Enfileirar e
cancelar são `<Form method="post">` e funcionam sem JavaScript; com JavaScript, a página se atualiza sozinha enquanto
há tarefa ativa. A sessão dura 8 horas e o login bloqueia o cliente por 15 minutos após 5 senhas erradas. Detalhes
das cargas em [`backend/docs/cargas.md`](../backend/docs/cargas.md).

## Implantação

Imagem pelo `Dockerfile`: Node 24 no Alpine, só dependências de produção, com o usuário sem privilégios `node`. O
servidor é próprio, no lugar do `react-router-serve` (que registrava toda URL com a query string): o Node roda
direto `infra/server/start.server.ts` (Express com `@react-router/express`), depois de carregar a telemetria com
`node --import`. Ele serve `/assets/` com cache imutável de um ano e o resto do build do cliente, desliga o
`X-Powered-By`, não comprime (o Caddy já comprime com zstd/gzip) e fecha com o SIGTERM do `docker stop`. O
`compose.yaml`, o `Caddyfile` e o script de atualização do servidor (`atualizar.sh`) ficam em
[`backend/implantacao/`](../backend/implantacao).
