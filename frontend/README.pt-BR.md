# NexoPúblico — frontend

Site do NexoPúblico em React Router 8 com renderização no servidor. Lê só a API do próprio projeto
(`nexopublico-backend`); nenhuma página chama a Câmara. A arquitetura do backend e as especificações estão em
`nexopublico-backend/docs/`.

## Estrutura

```
app/
├── routes/       Páginas (componente + loader). Rotas aninhadas são pastas com layout.tsx; nenhum arquivo
│                 com ponto no nome. routes/incorporar/: gráficos para outros sites, sem cabeçalho e rodapé.
├── arquivos/     Rotas de recurso: devolvem um arquivo, sem página (robots.txt, sitemap, imagens de prévia,
│                 feeds Atom). Registradas em routes.ts como as páginas.
├── redirecionamentos/  Endereços antigos que mudaram: só um redirecionamento 301, sem página.
├── components/   Componentes por domínio (deputado.tsx, tabela.tsx, filtros.tsx...).
├── lib/          Funções e hooks sem interface. *.server.ts só roda no servidor.
├── server/       Chamadas à API por domínio (*.server.ts).
└── types/        Tipos das respostas da API, por domínio.
```

## Convenções

- **Estrutura da página:** barra lateral (a partir de lg) e cabeçalho com menu abaixo disso (`components/layout.tsx`);
  cada página abre com a barra da página, trilha e ações (`BarraPagina`, gerada por `TituloPagina`). O conteúdo usa a
  grade de 12 colunas com blocos de 3, 6, 9 ou 12 (`grade-12`, `s3`, `s6`, `s9`, `s12` em `app.css`) e espaçamento de
  12, 24 e 36 px (3, 6 e 9 na escala do Tailwind): 12 dentro dos componentes, 24 entre blocos e dentro dos cartões, 36
  nas margens. Linhas de três cartões são 3 + 3 + 6; filtros ao lado dos resultados, 3 + 9.
- **Gráficos de comparação:** `components/comparacao.tsx` (régua, pontos por grupo, distribuição, mapa por UF,
  minigráfico). Paleta validada em `app.css` (`--color-serie-*`, `--color-voto-*`); mapas de calor e mapa por UF com a
  escala verde → amarelo → vermelho de `lib/cores.ts`, sempre com o valor escrito; escala que não começa em zero é dita
  no subtítulo; toda marca tem dica com o valor.

- **Metadados da página:** toda página usa `MetaPagina` (`components/compartilhamento.tsx`) em vez de
  `<title>` e `<meta>` soltos. Ele acrescenta "— NexoPúblico", a descrição, o endereço canônico (sem
  parâmetros) ou `noindex`, a prévia de compartilhamento (Open Graph) e o feed da página.
- **Citação:** páginas com dados terminam com `ComoCitar` (`components/citacao.tsx`), que recebe os conjuntos
  da Câmara usados (`FONTES`, `lib/citacao.ts`) e os valores efetivos dos parâmetros.
- **Exports comuns das rotas:** `export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";`.
- **Listagens e filtros:** `SecaoListagem`/`TabelaPaginada` (`components/tabela.tsx`) e os campos de
  `components/filtros.tsx`. Os filtros são formulários GET e funcionam sem JavaScript.
- **Link permanente:** `linkPermanente` (`lib/link-permanente.ts`) junta os parâmetros da URL aos valores
  efetivos que a página usou no lugar dos ausentes (legislatura atual, ano mais recente).
- **Contas:** `lib/conta.server.ts`. O token da sessão fica no cookie `__Host-nexo_sessao` (HttpOnly, Secure,
  SameSite=Lax) e só o servidor do site o envia ao backend (`/interno/conta/*`). Toda action de conta chama
  `exigirMesmaOrigem` (Origin contra `NEXO_SITE_URL`); páginas com sessão saem com `Cache-Control: private, no-store`.
  Os formulários são `<Form method="post">` e funcionam sem JavaScript: a action devolve a próxima etapa ou o erro.
- **Seguir (alertas):** `BotaoSeguir` (`components/conta.tsx`) posta em `/seguir` e volta à página. Em páginas
  sem cache no navegador, o loader passa o estado com `estaSeguindo`; nas que usam `comCache`, o botão consulta
  `/conta/seguimentos` (o estado é pessoal e não pode ir para o cache da aba). `/descadastro` atende o link dos
  e-mails e o descadastro de um clique dos provedores (sem conferência de origem; o token é a autorização).
- **Relatórios com IA:** `routes/relatorios.tsx` e `lib/relatorio/` (modelos e preços, prompt de sistema
  versionado, montagem do contexto, chamada ao provedor). A chave da Anthropic fica só no navegador e a chamada sai
  dele, com o SDK carregado por import dinâmico. Só `/relatorios` tem `api.anthropic.com` na CSP (Caddyfile): todo
  link para lá usa `reloadDocument` (`LinkRelatorio`, menu). O texto gerado passa por `TextoRelatorio`, que não
  renderiza HTML nem imagens. Ao mudar o prompt, mudar `VERSAO_SISTEMA`; ao mudar preços, `REVISAO_PRECOS`.
- **Termos de uso e Política de privacidade:** `routes/termos.tsx` e `routes/privacidade.tsx`, montados com
  `components/documento-legal.tsx`. Ao mudar o texto, mudar a versão em `lib/termos.ts` e em
  `PoliticaPrivacidade.VERSAO` no backend; fundamentação e procedimento em `nexopublico-backend/docs/conformidade-legal.md`.
- **Chamadas à API:** `obter` (em nome do visitante, sujeita ao limite por IP da API) ou `obterComCache`
  (compartilhada entre visitantes, em memória por alguns minutos).

## Comandos

| Comando | Uso |
|---|---|
| `npm run dev` | Servidor de desenvolvimento |
| `npm run build` / `npm start` | Build de produção e servidor |
| `npm run typecheck` | Tipos das rotas e `tsc` |
| `npm test` | Testes das funções puras (`app/**/*.test.ts`, Vitest) |

## Variáveis de ambiente

| Variável | Uso | Padrão |
|---|---|---|
| `NEXO_API_URL` | Endereço interno da API | `http://localhost:8080` |
| `NEXO_API_PUBLICA_URL` | Endereço público da API (links do Swagger) | `NEXO_API_URL` |
| `NEXO_SITE_URL` | Endereço público do site: canônico, prévias, sitemap, feeds, citações | sem: essas partes ficam de fora |
| `NEXO_CABECALHO_IP` | Cabeçalho com o IP do visitante, escrito pelo proxy (ex.: `X-Real-IP`) | sem: IP desconhecido, sem limites por visitante |
| `NEXO_INTERNO_USUARIO` / `NEXO_INTERNO_SENHA` | Credencial dos endpoints `/interno` (visitas) e do limite por visitante na API | `frontend` / sem: visitas não contadas |
| `NEXO_LIMITE_PAGINAS_POR_MINUTO` / `NEXO_LIMITE_PAGINAS_RAJADA` | Limite de páginas por IP | `60` / `30` |
| `NEXO_API_TIMEOUT_MS` | Tempo máximo de uma chamada à API | `20000` |
| `NEXO_REPOSITORIO_URL` | Link do repositório no rodapé | sem: link oculto |
| `NEXO_EMAIL_PRIVACIDADE` | Contato de privacidade nos Termos de uso e na Política de privacidade | `privacidade@gfmachado.dev.br` |
| `NEXO_CONTAS` | `true` liga as páginas de conta (`/entrar`, `/cadastro`, `/conta`...); exige `NEXO_INTERNO_SENHA`, `NEXO_SITE_URL` e as contas ligadas no backend | `false`: as páginas respondem 404 |
| `NEXO_PAINEL_SENHA` | Liga o painel de administração isolado (`/painel`), por onde o admin dispara e acompanha as cargas de dados. Exige também a credencial de `/admin` abaixo | sem: `/painel` responde 404 |
| `NEXO_ADMIN_SENHA` | Senha de `/admin` do backend (o mesmo valor do `NEXO_ADMIN_PASSWORD` do backend), com que o servidor do site chama as cargas pela rede interna. Aceita `NEXO_ADMIN_PASSWORD` no lugar | sem: `/painel` desligado |
| `NEXO_ADMIN_USUARIO` | Usuário de `/admin` do backend | `admin` |

## Painel de administração (`/painel`)

Área isolada (sem a moldura do site, `noindex`, sem cache, cookie próprio `__Host-nexo_painel`) por onde **só o
admin** gerencia as cargas de dados da Câmara: **enfileira várias**, de qualquer tipo que a aplicação consome
(cadastros, ano completo, proposições, eventos, votações, despesas, resumos), por ano **ou por intervalo de anos**
(uma tarefa por ano). Rodam **uma de cada vez** no servidor, com **cada etapa acompanhada ao vivo** (barra de
progresso e checklist por recurso).
Dá para cancelar tarefas pendentes e ver o histórico. O navegador nunca fala com o `/admin` do backend — só o
servidor do site, pela rede interna (fila em `/admin/cargas/fila`). Enfileirar e cancelar são `<Form method="post">`
(funcionam sem JavaScript); o acompanhamento ao vivo é a melhoria com JS. Liga com `NEXO_PAINEL_SENHA` + a credencial
de `/admin`; detalhes das cargas em [`nexopublico-backend/docs/cargas.md`](../nexopublico-backend/docs/cargas.md).

## Implantação

Imagem pelo `Dockerfile` (usuário `node`, só dependências de produção). O `compose.yaml` e o `Caddyfile` de
produção ficam em `nexopublico-backend/implantacao/`.
