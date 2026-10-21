# NexoPúblico — especificação: circulação e visibilidade

Este documento especifica sete funcionalidades que fazem o conteúdo do NexoPúblico circular fora do site
(links compartilhados, citações, buscadores, bases baixadas, gráficos incorporados e feeds) e uma medição
que permite saber se isso acontece. Ele segue [`arquitetura.md`](arquitetura.md): camadas, nomes e checklist
de endpoint valem aqui sem exceção. Onde esta especificação precisa de uma convenção nova, ela é declarada
na seção 2 e entra no `arquitetura.md` junto com o código.

Estado: aprovado em 21/10/2026, com as decisões da seção 11. Implementado em 21/10/2026; resultado, medições e desvios na seção 13.

---

## 0. Resumo

| Id | Funcionalidade | Para quem usa o site | Para a visibilidade do projeto | Esforço |
|---|---|---|---|---|
| F0 | Origem das visitas e acessos a arquivos | Transparência sobre o próprio site (página Sobre) | Mede o efeito de F1 a F6 | M |
| F1 | Prévia de compartilhamento (Open Graph) | O link mostra o conteúdo antes de ser aberto | Cada link postado vira um cartão com o nome do projeto | M |
| F2 | Como citar e link permanente | Citação com fonte, data da carga e hash do arquivo de origem | Citações em matérias e trabalhos acadêmicos | P |
| F3 | Sitemap e indexação | A página aparece em buscadores | Tráfego orgânico | M |
| F4 | Base para download | Conjuntos completos em CSV com dicionário | Indexação em buscadores de dados e reuso acadêmico | G |
| F5 | Gráficos incorporáveis | Matérias e blogs mostram o gráfico com dados atuais | Cada incorporação mostra o projeto como fonte | M |
| F6 | Feeds Atom | Acompanhar votações, deputados e temas sem voltar ao site | Leitores de feed e republicação automática | M |

Esforço: **P** até 1 dia de trabalho; **M** de 2 a 4 dias; **G** 5 dias ou mais. Estimativas, não medidas.

Ordem recomendada (seção 10): base comum e F0 → F1, F2 e F3 → F4 → F5 e F6.

---

## 1. Objetivo, escopo e critérios

### 1.1 Objetivo

Hoje, o conteúdo do NexoPúblico só é visto por quem abre o site. Não há prévia ao compartilhar um link
(nenhuma página tem `og:*`), não há `sitemap.xml`, não há forma estruturada de citar uma página, nem
como obter uma base completa sem percorrer a API. Também não há como saber de onde vêm os visitantes.

### 1.2 Fora do escopo

- Contas de usuário, alertas por e-mail ou notificações push (exigiriam guardar dados pessoais).
- Rankings ou destaques do tipo "quem mais gasta" em prévias, feeds ou imagens.
- Ferramentas de terceiros para medir acesso (Google Analytics e similares): a contagem continua no
  próprio servidor, sem cookies (ver V6).
- Versões históricas dos dados: o banco guarda só o estado atual de cada conjunto (limitação declarada em F2).

### 1.3 Critérios que valem para todas as funcionalidades

1. **Tom científico.** Todo número publicado fora do site (imagem, feed, citação, base) leva unidade,
   período, fonte e data da carga. Nenhum adjetivo avaliativo. A comparação, quando houver, é com a mediana,
   como nas páginas.
2. **O banco é a fonte.** Nenhuma funcionalidade chama a Câmara. Imagens, feeds e sitemaps leem a API do
   próprio projeto.
3. **Custo limitado por construção.** Toda chave de cache vinda de URL é validada contra um conjunto
   finito (ids existentes, legislaturas e anos da base). Todo processamento caro tem teto de concorrência.
4. **Funciona sem JavaScript** onde houver interface (citação, incorporação, links de feed), como os filtros.
5. **Dados pessoais.** Fornecedor identificado por CPF (pessoa física; 214 dos 22.219 fornecedores na base
   local de 2025) não entra em sitemap, prévia nem feed, e na base para download o CPF sai mascarado (decisão D-4, seção 11).

---

## 2. Decisões transversais

### 2.1 URL pública do site: `NEXO_SITE_URL`

Prévias, sitemaps, feeds e citações precisam de URLs absolutas. Hoje o frontend só conhece a URL pública
da API (`NEXO_API_PUBLICA_URL`).

- Nova variável `NEXO_SITE_URL` (`https://nexopub.gfmachado.dev.br`), lida em
  `app/lib/config.server.ts` como `config.siteUrl`, sem barra final.
- Em produção, sem a variável, o servidor registra um aviso na inicialização (como já faz com
  `NEXO_CABECALHO_IP`) e as funcionalidades que dependem dela devolvem 404 (`sitemap.xml`, feeds) ou omitem
  as tags (`og:*`). Nunca usar o cabeçalho `Host` da requisição: ele é controlado pelo cliente.
- O root loader passa `siteUrl` às páginas, como já passa `apiPublica`.

### 2.2 Rotas que devolvem arquivos: `app/arquivos/`

A regra do frontend é "`app/routes/` contém só páginas". Imagens, XML e o `robots.txt` são rotas de
recurso (só `loader`, sem componente) e por isso **não** ficam em `app/routes/`:

```
app/
├── routes/      páginas (componente + loader)              — inalterado
└── arquivos/    rotas de recurso: devolvem um arquivo, sem componente
    ├── robots.ts          /robots.txt          (F3; substitui public/robots.txt)
    ├── sitemap.ts         /sitemap.xml e /sitemaps/:arquivo   (F3)
    ├── imagem.ts          /imagens/:tipo/:id.png              (F1)
    └── feed.ts            /feeds/...                          (F6)
```

Registradas em `app/routes.ts` como as páginas. Nenhum arquivo com ponto no nome; o ponto fica só no
caminho da URL (`route("sitemap.xml", "arquivos/sitemap.ts")`).

### 2.3 Contagem de visitas exclui rotas de recurso

O middleware raiz (`root.tsx`) roda também para as rotas de `app/arquivos/`. Hoje `contarVisita` conta
qualquer `GET` com 200 que não seja pré-carregamento. Com F1, cada imagem buscada pelo WhatsApp contaria uma
página vista.

Regra nova em `app/lib/visitas.server.ts`: conta só respostas de **documento** (`Content-Type: text/html`) e
de **navegação** (caminho terminado em `.data`). As rotas de recurso são medidas à parte (F0, "acessos a
arquivos"). O limite de páginas por visitante continua valendo para elas: uma rajada de imagens ou feeds de
um mesmo IP é limitada como uma rajada de páginas.

### 2.4 Link permanente: parâmetros efetivos

Várias páginas têm valores padrão que mudam com o tempo: `/deputados/220593` mostra a legislatura atual,
`/gastos` mostra o ano corrente. Um link sem parâmetros, citado hoje, mostra outro conteúdo em 2027.

- **Link permanente** = caminho + todos os parâmetros que definem o conteúdo, **com os padrões resolvidos**
  (ex.: `/deputados/220593?legislatura=57`), em ordem alfabética. Usado em citações (F2), incorporações (F5) e
  na prévia (F1, `og:url` não; ver 4.4).
- O valor padrão é resolvido em lugares diferentes (no loader, como o ano de `/gastos`, ou no backend, como a
  legislatura do deputado), mas as respostas já devolvem o valor efetivo (`perfil.legislatura`,
  `panorama.ano`, `periodo.ano`). Cada página passa esses valores (`efetivos`) aos componentes que montam o
  link permanente; nenhuma página recalcula um padrão.
- Função pura `linkPermanente(siteUrl, caminho, atuais, efetivos)` em `app/lib/link-permanente.ts`, com
  teste: os parâmetros da URL têm precedência, os efetivos preenchem os ausentes, vazios saem, e a ordem é
  alfabética.

### 2.5 Metadados de página: um componente, sem `<title>` solto

Hoje 25 dos 31 arquivos de `app/routes/` escrevem `<title>` em JSX (o React 19 o move para o `<head>`); os demais não definem título próprio. F1 e F3 acrescentam
descrição, canônico, Open Graph, `robots` e `alternate` de feed. Para não repetir esse bloco em 25 rotas, um
componente substitui o `<title>`:

```tsx
// app/components/compartilhamento.tsx
<MetaPagina
  titulo="Fulano (PL-SP) — 57ª legislatura"          // vira "… — NexoPúblico" no <title>
  descricao="Gasto da cota de R$ 1.234.567 na 57ª legislatura até 19/10/2026 (mediana da Câmara: R$ 1.100.000). Dados da Câmara dos Deputados."
  imagem={{ caminho: "/imagens/deputados/220593.png", parametros: { legislatura: "57" }, alt: "…" }}
  indexar                                                // false → <meta name="robots" content="noindex">
  feed={{ caminho: "/feeds/deputados/220593.xml", titulo: "Votos e proposições de Fulano" }}
/>
```

A troca é mecânica e vem num commit próprio, antes de F1 (seção 10).

### 2.6 Medição antes e depois

Cada funcionalidade tem um critério de aceite técnico e uma medida de uso definida em F0. O efeito de uma
funcionalidade só pode ser estimado comparando períodos, e a comparação tem viés (sazonalidade do noticiário
político, divulgação externa). Os textos de resultados devem declarar isso.

---

## 3. F0 — Origem das visitas e acessos a arquivos

### 3.1 O que mede

| Medida | Unidade | Definição |
|---|---|---|
| Visitas por origem | visita (navegador distinto num dia, como em V6) | Visita cuja **primeira página do dia** chegou com cabeçalho `Referer` de outro domínio. A origem é o nome do host do `Referer`, sem `www.` e sem porta. Sem `Referer`, a origem é "direta ou desconhecida". |
| Visitas incorporadas por origem | visita | Igual, mas em páginas de `/incorporar/*` (F5): a origem é o site que incorporou o gráfico. |
| Pré-visualizações geradas | requisição | Pedidos de `/imagens/*` (F1), por plataforma (User-Agent do robô de pré-visualização). |
| Leituras de feed | requisição | Pedidos de `/feeds/*` (F6) com resposta 200 ou 304, por feed. |
| Sitemaps lidos | requisição | Pedidos de `/sitemap.xml` e `/sitemaps/*` (F3), por buscador. |
| Downloads | requisição | Pedidos de arquivos da base (F4) com resposta 200 ou 206, por conjunto. |

**Limitações, publicadas junto com as medidas:**
- O `Referer` falta com frequência: aplicativos (WhatsApp, Instagram, clientes de e-mail) não o enviam, e
  navegadores e extensões podem suprimi-lo. "Direta ou desconhecida" inclui esses casos e não significa
  "digitou o endereço".
- O `Referer` é enviado pelo cliente e pode ser falsificado.
- Pré-visualizações contam pedidos dos robôs das plataformas, não pessoas. Uma plataforma pode buscar a
  imagem uma vez e guardá-la para todos os que viram o link.

### 3.2 Backend

**Migração `V7__origem_das_visitas.sql`** (comentário de cabeçalho no formato de V6, com as unidades):

```sql
CREATE TABLE leitura.origens_dia (
    dia      date     NOT NULL,
    tipo     text     NOT NULL CHECK (tipo IN ('pagina', 'incorporado')),
    origem   text     NOT NULL,               -- host normalizado; '' = direta ou desconhecida; '*' = outras
    visitas  integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, origem)
);

CREATE TABLE leitura.acessos_arquivo_dia (
    dia         date     NOT NULL,
    tipo        text     NOT NULL CHECK (tipo IN ('imagem', 'feed', 'sitemap', 'download')),
    detalhe     text     NOT NULL,            -- plataforma, feed, buscador ou conjunto (valores finitos)
    requisicoes integer  NOT NULL DEFAULT 0,
    PRIMARY KEY (dia, tipo, detalhe)
);
```

**Teto de cardinalidade.** O host vem do cliente: sem teto, um laço com `Referer` aleatório criaria uma linha
por requisição. Até 500 origens distintas por dia e tipo; acima disso, a visita conta em `origem = '*'`.
O teto é aplicado no `INSERT` (contagem das linhas do dia), como o teto da fila em `FilaSobDemandaAdapter`.

**Camadas:**

| Camada | Elemento | Responsabilidade |
|---|---|---|
| `core/rule` | `OrigemVisita.de(String referer)` | Extrai o host; minúsculas; remove `www.` e porta; valida o formato (rótulos `[a-z0-9-]`, até 253 caracteres); devolve `""` quando falta, não é http(s), é IP literal ou é inválido. Sem Spring. O servidor do site só envia o Referer quando ele aponta para outro site. |
| `core/rule` | `PlataformaPreVisualizacao.de(String userAgent)` | `whatsapp`, `facebook`, `x`, `linkedin`, `telegram`, `slack`, `discord`, `bluesky`, `google`, `bing` ou `outra`, por padrões fixos de User-Agent (lista no código, com a referência de cada padrão). |
| `core/port` | `VisitaPorta.registrarOrigem(LocalDate dia, String tipo, String origem, int tetoOrigens)` | Novo método. |
| `core/port` | `AcessoArquivoPorta.registrar(LocalDate dia, String tipo, String detalhe)` | Nova porta. |
| `application/usecases/cases/visitas` | `RegistrarVisitaUsecase` | `Pedido` ganha `origem` e `tipo`. Em `VISITA_NOVA`, chama `registrarOrigem`. |
| `application/usecases/cases/visitas` | `RegistrarAcessoArquivoUsecase` | Valida `tipo` e `detalhe` contra os conjuntos finitos e grava. |
| `application/usecases/cases/visitas` | `ConsultarOrigensUsecase` | Últimos 30 dias: visitas por tipo e origem (origens com menos de 5 visitas somadas em `*`) e requisições por tipo e detalhe. `VisitasService.consultar` devolve `VisitasResultadoDTO` (contagens + origens). |
| `repository/adapter` | `VisitaAdapter`, `AcessoArquivoAdapter` | `INSERT … ON CONFLICT DO UPDATE SET visitas = visitas + 1`. |
| `presentation/api` | `InternoApi` | `Visita` ganha `@Size(max = 2048) String referer` e `@Pattern(regexp = "pagina\|incorporado") String tipo`. Novo `POST /interno/acessos` com `{tipo, detalhe}` (204 sempre). |
| `presentation/response` | resposta de `/api/sobre/visitas` | Campo novo `origens` com `inicio`, `fim`, `minimoPorOrigem`, `visitas` e `arquivos`. Campos existentes inalterados. |

O limiar de 5 visitas por origem na publicação evita expor domínios internos ou de baixa circulação (por
exemplo, a intranet de uma empresa). Ele vale só para o que é publicado em `/sobre`; o banco guarda todas
as origens dentro do teto.

### 3.3 Frontend

- `app/lib/visitas.server.ts`: envia `referer` só quando o host dele difere do host de `NEXO_SITE_URL`
  (cortado em 2048 caracteres) e `tipo` (`incorporado` nos caminhos `/incorporar/*`, ver F5; o middleware não
  conhece o `handle` da rota). A normalização é do backend (`OrigemVisita`), para a regra ficar em um lugar só.
- `app/lib/acessos.server.ts`: `registrarAcesso(tipo, detalhe)`, chamado pelas rotas de `app/arquivos/`
  depois de montar a resposta, sem esperar (`void … .catch(() => {})`), como `contarVisita`.
- `/sobre`, seção "Visitas ao site": duas tabelas novas, "Origem das visitas (30 dias)" e "Acessos a
  arquivos (30 dias)", com as definições e limitações de 3.1 no texto da seção. Reusa `Tabela` de
  `components/tabela.tsx`.

### 3.4 Testes e aceite

- `OrigemVisitaTest`, `PlataformaPreVisualizacaoTest`: tabelas de entrada e saída, incluindo `Referer`
  inválido, IP literal, IDN (`xn--`), host do próprio site e porta.
- `VisitasIntegracaoTest`: a primeira página do dia registra a origem; a segunda, de outra origem, não; acima
  de 500 origens no dia, a contagem vai para `*`; `/api/sobre/visitas` omite origens com menos de 5 visitas.
- Aceite: na pilha local, uma página aberta a partir de um `Referer` externo aparece em `/sobre` (após o
  limiar), e uma imagem pedida com User-Agent do WhatsApp conta em "Pré-visualizações geradas", não em visitas.

---

## 4. F1 — Prévia de compartilhamento

### 4.1 Comportamento

Ao colar o link de uma página do NexoPúblico em WhatsApp, Telegram, X, Bluesky, LinkedIn, Facebook, Slack ou
Discord, aparece um cartão com título, descrição de uma frase e uma imagem 1200×630 com os números da página,
a fonte e a data da carga.

### 4.2 Conteúdo por tipo de página

Imagem e descrição dizem a mesma coisa. Todo número tem período e referência; nenhum texto avalia.

| Página | Título da imagem | Linhas de dados | Rodapé (todas) |
|---|---|---|---|
| Deputado (`/deputados/:id`, abas) | Nome, partido-UF | Legislatura e período coberto; gasto da cota no período e mediana da Câmara; presença em votações nominais (parte/total e %) e mediana | "Dados: Câmara dos Deputados · carga de dd/mm/aaaa · domínio" |
| Votação | Proposição (sigla nº/ano) ou descrição | Data e órgão; resultado como registrado; placar Sim / Não / outros | idem |
| Proposição | Sigla nº/ano | Ementa (até 220 caracteres, corte em palavra, com "…"); situação; data de apresentação | idem |
| Partido | Sigla e nome | Legislatura; bancada atual; número de deputados que passaram pelo partido na legislatura | idem |
| Frente | Título | Legislatura; número de membros | idem |
| Órgão | Sigla e nome | Tipo; número de membros | idem |
| Fornecedor com CNPJ | Nome | CNPJ; total recebido no ano e número de deputados | idem |
| Fornecedor com CPF | — | Imagem genérica da seção; página com `noindex` | — |
| Listagens, análises, Sobre | Nome da seção | Uma frase fixa do que a seção mostra | idem |

`og:image:alt` e `<meta name="description">` repetem as linhas de dados em texto corrido, com no máximo 160
caracteres na descrição.

### 4.3 Geração das imagens

**Decisão:** template em JSX convertido em SVG por `satori` e rasterizado em PNG por `@resvg/resvg-wasm`.

| Alternativa | Motivo de não usar |
|---|---|
| Imagem fixa por seção | Não mostra o conteúdo da página, que é o objetivo. |
| SVG como `og:image` | WhatsApp, X, LinkedIn e Facebook não aceitam SVG. |
| SVG montado à mão + rasterizador | Quebra de linha de texto (ementas, nomes longos) teria de ser implementada e testada à parte; o `satori` faz o layout em flexbox. |
| Navegador sem interface (Playwright) | Centenas de MB na imagem e um processo de navegador por renderização. |
| `@resvg/resvg-js` (nativo) | Binário por plataforma; a imagem `node:24-alpine` (musl) exige o pacote certo. A versão WASM roda em qualquer plataforma, com custo de CPU maior, compensado pelo cache. |

Dependências novas (`dependencies`): `satori` e `@resvg/resvg-wasm` (ambas MPL-2.0). Fontes: Inter 400 e 700 em
TTF (OFL), em `fontes/` na raiz do frontend, copiadas pelo `Dockerfile` (`COPY fontes /app/fontes`) e lidas
uma vez na inicialização. O arquivo `.wasm` é lido de `node_modules/@resvg/resvg-wasm/`, presente na imagem
final (`npm ci --omit=dev`).

**Arquivos:**

| Arquivo | Conteúdo |
|---|---|
| `app/arquivos/imagem.ts` | Rota `imagens/:tipo/:id.png`. Valida `tipo` (lista fechada), `id` (inteiro ou id de votação) e parâmetros (`legislatura` ∈ referências, `ano` ∈ anos da base); senão, 404. Busca os dados, chama a renderização, responde PNG. |
| `app/lib/imagem.server.tsx` | Templates (um componente por tipo, mesma moldura), carga de fontes e WASM, `renderizar(elemento): Promise<Uint8Array>`, cache e teto de concorrência. |
| `app/server/compartilhamento.server.ts` | Dados de cada tipo, só por `obterComCache` (sem visitante: o robô da plataforma não é o visitante e não deve gastar a cota de ninguém). |
| `app/components/compartilhamento.tsx` | `MetaPagina` (seção 2.5). |

**Cache e custo:**
- Cache em memória (LRU) de 300 imagens. Chave: `tipo:id:parametros:versaoDados`, em que `versaoDados` é a
  data da última carga (`situacaoDados`). Uma carga nova invalida as imagens sem processo explícito.
- Teto de 2 renderizações simultâneas e fila de espera de 2 s; acima disso, 503 com `Retry-After: 5` (o
  mesmo padrão de `ConsultasPesadas` no backend).
- Resposta: `Content-Type: image/png`, `Cache-Control: public, max-age=3600, s-maxage=86400`,
  `ETag` = hash da chave. O Cloudflare guarda a imagem; o servidor só renderiza na primeira busca de cada
  plataforma.
- Medida a registrar na implementação: tempo de renderização (mediana e p95) e tamanho do PNG por tipo, na
  pilha local, para confirmar o teto.

### 4.4 Tags

Emitidas por `MetaPagina`:

```html
<title>{titulo} — NexoPúblico</title>
<meta name="description" content="{descricao}">
<link rel="canonical" href="{siteUrl}{caminho sem parâmetros}">
<meta property="og:site_name" content="NexoPúblico">
<meta property="og:locale" content="pt_BR">
<meta property="og:type" content="website">
<meta property="og:title" content="{titulo}">
<meta property="og:description" content="{descricao}">
<meta property="og:url" content="{siteUrl}{caminho sem parâmetros}">
<meta property="og:image" content="{siteUrl}/imagens/{tipo}/{id}.png?{parametros efetivos}">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="{alt}">
<meta name="twitter:card" content="summary_large_image">
```

`canonical` e `og:url` ficam **sem parâmetros**, porque o `robots.txt` exclui `/*?` dos buscadores e um
canônico com parâmetros apontaria para uma URL não rastreável. A imagem, por outro lado, leva os parâmetros
efetivos: quem compartilha a 56ª legislatura vê a imagem da 56ª.

### 4.5 Segurança

- A rota de imagem não aceita texto livre: todo texto da imagem vem da API, nunca da URL.
- A foto do deputado (servida por `camara.leg.br`) não entra na imagem: buscá-la exigiria chamar outro
  servidor durante a renderização, sem controle de tempo nem de conteúdo.
- O teto de concorrência e o LRU limitam CPU e memória; o limite de páginas por visitante (60/min) vale
  também para `/imagens/*`.

### 4.6 Testes e aceite

- Unitários (Vitest, primeiro uso no frontend; script `"test": "vitest run"`): truncamento da ementa,
  montagem da descrição de cada tipo (sem adjetivos; com unidade e período), validação de parâmetros.
- Renderização: um teste gera o PNG de cada tipo com dados fixos e confere dimensões e assinatura PNG.
- Aceite: o "Sharing Debugger" do Facebook e o "Post Inspector" do LinkedIn mostram a prévia de uma página
  de deputado, votação e proposição na implantação; o WhatsApp mostra o cartão.

---

## 5. F2 — Como citar e link permanente

### 5.1 Comportamento

No fim de cada página com dados, uma seção recolhível "Como citar esta página" (`<details>`, funciona sem
JavaScript) com:

1. **Link permanente** (seção 2.4), com botão de copiar.
2. **Citação** em ABNT (NBR 6023:2018, documento on-line), APA 7 e BibTeX, cada uma num `<pre>` com botão de
   copiar e, no BibTeX, um link para baixar o `.bib`.
3. **Origem dos dados**: para cada arquivo da Câmara usado pela página, o nome do conjunto, o ano, a URL do
   arquivo, a data da carga e o SHA-256 do arquivo carregado.
4. **Limitação**, sempre visível: "O NexoPúblico guarda só a versão mais recente de cada conjunto. Se a
   Câmara corrigir um dado, esta página passa a mostrar o valor corrigido, e o hash acima muda. Para
   reproduzir um resultado, guarde o hash e baixe o arquivo da Câmara."

Exemplo (ABNT):

> NEXOPÚBLICO. **Fulano (PL-SP): gastos da cota parlamentar na 57ª legislatura**. Dados da Câmara dos
> Deputados, arquivo Ano-2025.csv.zip, carga de 19 out. 2026 (SHA-256 4f1c…9a2e). Disponível em:
> https://…/deputados/220593?legislatura=57. Acesso em: 21 out. 2026.

### 5.2 Backend

O hash e a URL de cada arquivo já são gravados em `controle.carga` (`hash_conteudo`, `origem`), mas não
saem na API. Mudança em `/api/sobre/dados`:

| Camada | Mudança |
|---|---|
| `core/model/consulta/ReferenciasConsulta` | `UltimaCarga` ganha `int cargaId`, `String origem` (URL do arquivo ou da API) e `String sha256` (hexadecimal; null nas cargas pela API). |
| `repository/adapter/consulta/ConsultaReferenciasAdapter.situacaoDados()` | `SELECT` acrescenta `id, origem, encode(hash_conteudo, 'hex')`. Mesmo `DISTINCT ON`. |
| `presentation/response` + mapper | Três campos novos na resposta. Os existentes não mudam. |
| Cache | Inalterado: `situacao-dados` já é limpo ao fim de cada carga. |

Teste: `ConsultasIntegracaoTest` confere os campos novos com a base de teste, cujos arquivos de frentes e
despesas passam pelo caminho real de ingestão e, portanto, têm hash.

### 5.3 Frontend

| Arquivo | Conteúdo |
|---|---|
| `app/lib/citacao.ts` | Funções puras `abnt(c)`, `apa(c)`, `bibtex(c)` sobre um tipo `Citacao` {título, linkPermanente, acessoEm, arquivos[]}. Datas no formato de cada norma (ABNT: "21 out. 2026"). Escape de BibTeX (`{}`, `%`, `&`, `_`). |
| `app/lib/citacao.ts` | `RECURSOS_POR_PAGINA`: mapa da página para os recursos de `controle.carga` que ela usa (ex.: gastos do deputado → `despesas`; votação → `votacoes`, `votacoes_votos`, `votacoes_orientacoes`). |
| `app/components/citacao.tsx` | `ComoCitar`: a seção de 5.1. Reusa `CopiarLink` (generalizado para `CopiarTexto`) de `components/ui.tsx` e `baixarCsv` (generalizado para `baixarArquivo`) de `lib/csv.ts`. |

O título da citação é o mesmo de `MetaPagina`; a página passa um só objeto para os dois. A data de acesso é
a do servidor no fuso de Brasília (`lib/datas.ts`), por ser a data em que o conteúdo foi gerado.

Autor: NexoPúblico, com Gustavo Machado como responsável (decisão D-3).

### 5.4 Testes e aceite

- `citacao.test.ts`: as três formas para uma página de deputado e uma de votação, comparadas com textos
  escritos à mão a partir das normas; BibTeX com caracteres especiais.
- `link-permanente.test.ts`: ordem dos parâmetros, padrões resolvidos, parâmetros vazios omitidos.
- Aceite: o `.bib` baixado é lido sem erro pelo Zotero e pelo `biber`.

---

## 6. F3 — Sitemap e indexação

### 6.1 Comportamento

`/sitemap.xml` é um índice de sitemaps (protocolo sitemaps.org 0.9). Cada sitemap filho tem até 10.000 URLs
(o limite do protocolo é 50.000; o menor tamanho limita a memória por requisição). O `robots.txt` passa a
indicar o índice.

| Arquivo | Conteúdo | `lastmod` |
|---|---|---|
| `/sitemaps/paginas.xml` | Páginas fixas: `/`, listagens, análises, `/sobre`, `/dados` (F4) | data da última carga |
| `/sitemaps/deputados-{n}.xml` | Deputados com mandato numa legislatura que tenha votações ou despesas na base | `concluida_em` da carga em `core.deputado.carga_id` |
| `/sitemaps/proposicoes-{n}.xml` | Todas as proposições da base | idem, `core.proposicao.carga_id` |
| `/sitemaps/votacoes-{n}.xml` | Todas as votações | idem, `core.votacao.carga_id` |
| `/sitemaps/partidos-{n}.xml`, `frentes-`, `orgaos-` | Partidos e frentes das legislaturas da base; órgãos com membros ou eventos na base | idem |
| `/sitemaps/fornecedores-{n}.xml` | Só fornecedores com CNPJ (14 dígitos) e despesas na base | última carga de despesas em que aparecem (`core.fornecedor` não tem `carga_id`) |

Sem `changefreq` nem `priority`: o Google declara que ignora os dois.

### 6.2 Backend

O sitemap precisa de todos os ids, e a API pública pagina em 50 itens (108 mil proposições só em 2025
exigiriam 2.200 chamadas). Por isso um endpoint **interno** (fora da documentação pública, com credencial
INTERNO), com páginas de 10.000:

```
GET /interno/indice                     → { tipos: [ { tipo, total, atualizadoEm } ] }
GET /interno/indice/{tipo}?pagina=1     → { itens: [ { id, atualizadoEm } ], pagina, totalPaginas }
```

| Camada | Elemento |
|---|---|
| `core/model/consulta` | `IndiceConsulta` com `Tipo(tipo, total, atualizadoEm)` e `Item(String id, OffsetDateTime atualizadoEm)` |
| `core/port/consulta` | `ConsultaIndicePorta`: `tipos()`, `itens(TipoIndice tipo, int pagina, int itens)` |
| `core/model` | `enum TipoIndice { DEPUTADOS, PROPOSICOES, VOTACOES, PARTIDOS, FRENTES, ORGAOS, FORNECEDORES }` |
| `repository/adapter/consulta` | `ConsultaIndiceAdapter`: uma consulta por tipo com o critério de 6.1, `ORDER BY id LIMIT :itens OFFSET :deslocamento` (o `OFFSET` sobre a chave primária é suficiente para algumas dezenas de páginas) |
| `application/usecases/cases/referencias` | `ListarIndiceUsecase` |
| `application/service` | `ReferenciasService.indice(...)`, com `@Cacheable("indice")` (teto de entradas em `CacheConfig`; limpo ao fim das cargas como os demais) |
| `presentation/api` | `InternoApi`: os dois `GET` acima. `@Hidden`, como o resto de `/interno` |

O critério de inclusão de cada tipo fica documentado no Javadoc do adapter e é o mesmo de 6.1.

### 6.3 Frontend

| Arquivo | Conteúdo |
|---|---|
| `app/arquivos/robots.ts` | `/robots.txt` com o texto atual de `public/robots.txt` mais `Sitemap: {siteUrl}/sitemap.xml`. `public/robots.txt` é removido. |
| `app/arquivos/sitemap.ts` | `/sitemap.xml` (índice, a partir de `/interno/indice`) e `/sitemaps/:arquivo` (valida `{tipo}-{n}.xml` ou `paginas.xml`; senão, 404). XML com escape de `&`, `<`, `>`, `'`, `"`. |
| `app/lib/xml.ts` | Escape e montagem de XML, compartilhados com F6. |

Resposta: `Content-Type: application/xml; charset=utf-8`, `Cache-Control: public, max-age=21600`. Os
sitemaps leem o backend com a credencial INTERNO, sem visitante.

**`noindex`** (via `MetaPagina indexar={false}`): `/busca`, página não encontrada, páginas de erro,
fornecedor com CPF, `/incorporar/*` (F5).

### 6.4 Ações fora do código (pelo responsável do domínio)

1. Verificar o domínio no Google Search Console e no Bing Webmaster Tools (registro TXT no DNS do Cloudflare).
2. Enviar `/sitemap.xml` nos dois.
3. As medidas de impressões e cliques ficam nesses painéis; não são copiadas para o site.

### 6.5 Testes e aceite

- `IndiceIntegracaoTest`: totais e páginas por tipo na base de teste; fornecedor com CPF ausente;
  `pagina` além do total devolve lista vazia; sem credencial, 401.
- `xml.test.ts`: escape.
- Aceite: o índice e um sitemap filho passam no validador do Search Console; o número de URLs enviadas
  bate com `total` de `/interno/indice`.

---

## 7. F4 — Base para download

### 7.1 Comportamento

Página `/dados` com os conjuntos disponíveis, por ano: arquivo `.csv.gz`, número de linhas, tamanho, SHA-256,
data de geração e cargas de origem. Cada conjunto tem um dicionário de dados (nome, tipo, unidade e definição
de cada coluna) na página e em `datapackage.json` (Frictionless Data Package).

### 7.2 Conjuntos

| Conjunto | Granularidade | Partição | Colunas principais | Origem |
|---|---|---|---|---|
| `metricas-deputados` | deputado × ano | ano | id do deputado (Câmara), nome, legislatura, partido e UF no fim do ano, gasto líquido (R$), lançamentos, **numeradores e denominadores** de presença em votações, fidelidade, alinhamento com o governo, presença em reuniões; proposições apresentadas e transformadas | `leitura.resumo_deputado` |
| `despesas` | lançamento da cota | ano | data, deputado, partido e UF na data, categoria, documento do fornecedor, nome, valor do documento, glosa, valor líquido (R$), URL do documento | `core.despesa_*` |
| `votacoes` | votação | ano | id, data, órgão, descrição, proposição, resultado, placar | `core.votacao` |
| `votos` | voto nominal | ano | id da votação, deputado, partido e UF na data, voto, orientação do partido, orientação do governo | `core.voto_*` |
| `proposicoes` | proposição | ano de apresentação | id, sigla, número, ano, ementa, situação, data de apresentação, temas (`\|`), ids dos autores deputados | `core.proposicao` e filhas |

`metricas-deputados` é o conjunto que só existe aqui: os demais reorganizam dados que a Câmara já publica,
com chaves resolvidas entre arquivos. Publicar numeradores e denominadores, e não só percentuais, permite
refazer as métricas com outro critério.

**Formato:** CSV RFC 4180, UTF-8 sem BOM, separador vírgula, decimal com ponto, datas ISO 8601, valores em
reais com duas casas (o banco guarda centavos), vazio = ausente; comprimido com gzip.

**Valores de texto não são alterados.** A proteção contra fórmulas usada no CSV das tabelas do site (apóstrofo
antes de `= + - @`) mudaria o dado. O dicionário avisa que campos de texto podem começar com esses
caracteres e recomenda importá-los como texto em planilhas.

### 7.3 Backend

**Fluxo de geração**, dentro da trava das cargas, depois de uma carga que gravou algo:

```mermaid
sequenceDiagram
    autonumber
    participant S as SincronizacaoService
    participant U as GerarExportacoesUsecase
    participant A as ArmazenamentoExportacaoPorta (disco)
    participant E as ExportacaoPorta (banco)
    participant R as ExportacaoRegistroPorta
    participant DB as Postgres

    S->>U: executar(ano, conjuntos afetados)
    loop cada conjunto
        U->>A: novoArquivoTemporario()
        U->>E: escrever(conjunto, ano, saida gzip + SHA-256)
        E->>DB: COPY (SELECT …) TO STDOUT WITH (FORMAT csv, HEADER)
        U->>A: publicar(temporario, conjunto, ano) — rename atômico
        U->>R: registrar(conjunto, ano, linhas, bytes, sha256, cargas de origem)
        U->>A: apagarAnteriores(conjunto, ano)
    end
```

| Camada | Elemento | Responsabilidade |
|---|---|---|
| `core/model` | `ConjuntoExportacao` (enum), `Exportacao` (record: conjunto, ano, linhas, bytes, sha256, geradaEm, cargas) | |
| `core/port` | `ExportacaoPorta.escrever(ConjuntoExportacao, int ano, OutputStream)` → linhas | Consulta e escrita do CSV |
| `core/port` | `ArmazenamentoExportacaoPorta` | Temporário, publicação atômica, abrir para leitura, apagar versões anteriores |
| `core/port` | `ExportacaoRegistroPorta` | `controle.exportacao`: registrar e listar |
| `repository/adapter` | `ExportacaoAdapter` | `COPY … TO STDOUT` via `PGConnection.getCopyAPI()`; um `SELECT` por conjunto em `resources/exportacao/{conjunto}.sql` (como `resources/carga/`) |
| `infrastructure/exportacao` | `ArmazenamentoExportacaoDisco` | Diretório `nexopublico.exportacao.diretorio` (`NEXO_DIRETORIO_EXPORTACAO`), arquivos `{conjunto}-{ano}-{sha256[0..12]}.csv.gz` |
| `application/usecases/cases/exportacao` | `GerarExportacoesUsecase`, `ListarExportacoesUsecase`, `AbrirExportacaoUsecase` | |
| `application/service` | `ExportacaoService` | Leitura com `@Transactional(readOnly = true)`; geração chamada por `SincronizacaoService` |
| `presentation/api` | `DadosApi` (`@Tag(name = "Base para download")`) | ver contrato abaixo |
| `presentation/api` | `AdminCargasApi` | `POST /admin/exportacoes/{ano}`: regenera manualmente |

A interface `ExportacaoPorta` fica no `core` e não conhece o PostgreSQL; o `COPY` é detalhe do adapter, como
na ingestão.

**Migração `V8__exportacoes.sql`:**

```sql
CREATE TABLE controle.exportacao (
    id          integer     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conjunto    text        NOT NULL,
    ano         smallint    NOT NULL,
    arquivo     text        NOT NULL,
    linhas      integer     NOT NULL,
    bytes       bigint      NOT NULL,
    sha256      bytea       NOT NULL,
    cargas      integer[]   NOT NULL,       -- controle.carga de origem
    gerada_em   timestamptz NOT NULL DEFAULT now(),
    atual       boolean     NOT NULL DEFAULT true
);
CREATE UNIQUE INDEX exportacao_atual_idx ON controle.exportacao (conjunto, ano) WHERE atual;
```

**Quando gera:** `SincronizacaoService` chama `GerarExportacoesUsecase` ao fim de `carregarAno`,
`carregarDespesas` e `recalcularResumos`, só para os conjuntos cujas cargas terminaram como `CONCLUIDA`
(não `SEM_MUDANCAS`). Uma falha na exportação é registrada no log e não desfaz a carga: os dados no banco já
estão corretos, e a exportação anterior continua publicada.

**Contrato HTTP:**

```
GET /api/dados
  → { conjuntos: [ { conjunto, titulo, descricao, anos: [ { ano, url, linhas, bytes, sha256, geradaEm,
                     cargas: [ { cargaId, origem, sha256 } ] } ], dicionario: "/api/dados/{conjunto}/datapackage.json" } ] }

GET /api/dados/{conjunto}/{ano}.csv.gz
  → 200 application/gzip, Content-Disposition: attachment; filename="nexopublico-{conjunto}-{ano}.csv.gz"
    ETag: "{sha256}", Cache-Control: public, max-age=3600, Accept-Ranges: bytes (206 para Range)

GET /api/dados/{conjunto}/datapackage.json
  → Data Package com resources (um por ano), schema (Table Schema), sources (arquivos da Câmara + SHA-256),
    licenses (decisão D-2), created, version
```

**Dois ajustes na infraestrutura existente:**
1. `CacheHttpFilter` guarda o corpo inteiro em memória (`ContentCachingResponseWrapper`) para calcular o
   ETag. Um arquivo de dezenas de MB não pode passar por ele: `/api/dados/*/*.csv.gz` fica fora do filtro, e o
   controller define `ETag` (o SHA-256 já conhecido) e `Cache-Control`.
2. Cota de downloads: `DownloadsPorCliente` (mesmo desenho de `PedidosPorCliente`), 30 arquivos por IP por
   hora, 429 com `limite: "cota"`. Sem ela, o limite geral (120 req/min) permitiria a um IP transferir
   gigabytes por minuto. O Cloudflare guarda os arquivos (URL estável, `ETag`), o que reduz as transferências
   que chegam ao servidor; conferir na implantação se a extensão `.gz` está entre as que ele guarda por
   padrão ou criar uma Cache Rule.

### 7.4 Frontend

- `app/routes/dados.tsx`: tabela por conjunto e ano (reusa `Tabela`), dicionário de cada conjunto (lido de
  `datapackage.json`), botão de copiar o SHA-256, `ComoCitar` (F2) e `MetaPagina` (F1).
- **JSON-LD `schema.org/Dataset`** em `/dados`, um por conjunto: `name`, `description`, `creator`,
  `license`, `temporalCoverage`, `spatialCoverage` ("Brasil"), `isBasedOn` (URLs da Câmara) e
  `distribution` (`DataDownload` com `contentUrl` e `encodingFormat`). É o que o Google Dataset Search lê.
- Link "Base para download" no cabeçalho de `/sobre` e no rodapé.

### 7.5 Testes e aceite

- `ExportacaoIntegracaoTest`: gera os conjuntos da base de teste; confere cabeçalho, número de linhas
  (igual ao `count(*)` da origem), SHA-256 do arquivo, `ETag`, `Range` (206) e 304 com `If-None-Match`.
- Teste de ida e volta: o CSV de `metricas-deputados` relido recalcula as métricas exibidas em
  `/api/deputados/{id}` para os deputados da base de teste.
- Aceite: o Rich Results Test do Google reconhece os `Dataset` de `/dados`; o `datapackage.json` passa no
  `frictionless validate`.

---

## 8. F5 — Gráficos incorporáveis

### 8.1 Comportamento

Nas páginas com estes gráficos, um controle "Incorporar" (`<details>`) mostra o código `<iframe>` e uma
prévia. O gráfico incorporado mostra título, período, o gráfico, uma ressalva, "Fonte: Câmara dos Deputados ·
NexoPúblico · dados de dd/mm/aaaa" e um link para a página completa (`target="_blank"`).

| Incorporação | URL | Gráfico reusado |
|---|---|---|
| Gastos mensais de um deputado num ano | `/incorporar/deputados/:id/gastos?ano=` | `ColunasMensais` |
| Resultado de uma votação por partido | `/incorporar/votacoes/:id` | `BarraEmpilhada` por partido |
| Série mensal da cota na Câmara | `/incorporar/gastos?ano=` | `ColunasMensais` |

Parâmetros opcionais: `tema=claro|escuro` (padrão: o do sistema do leitor).

### 8.2 Frontend

- **Rotas** (são páginas, então ficam em `app/routes/`): `app/routes/incorporar/layout.tsx` e uma página por
  incorporação, sem nomes com ponto. As páginas exportam `handle = { moldura: false }`.
- **`root.tsx`:** o `Layout` lê `useMatches()`; se alguma rota tiver `handle.moldura === false`, não renderiza
  `Cabecalho`, `Rodape`, `AvisoFonte` nem `BarraProgresso`. É a única mudança no layout raiz.
- **Dados:** só `obterComCache` (TTL de 10 min), sem visitante: os leitores de uma matéria não gastam a própria
  cota de API ao ver o gráfico. As chaves são limitadas por validação (id existente, `ano` ∈ anos da base).
- **Sem JavaScript obrigatório:** os gráficos são SVG renderizados no servidor. Com JavaScript, a página
  envia a altura ao site hospedeiro por `postMessage({ tipo: "nexopublico:altura", altura })`; o trecho de
  código oferecido inclui o ouvinte opcional, e sem ele vale a altura fixa do `<iframe>`.
- **`components/incorporar.tsx`:** `Incorporar` (o controle de 8.1), com o código montado a partir do link
  permanente (seção 2.4).
- **Visitas:** contadas com `tipo = incorporado` (F0); a origem é o site que incorporou.

### 8.3 Caddy

Hoje todas as respostas têm `frame-ancestors 'none'`. As páginas de incorporação precisam ser exibidas em
`<iframe>` por qualquer site:

```caddy
@incorporar path /incorporar/*
header @incorporar Content-Security-Policy "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com; img-src 'self' data:; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'none'; frame-ancestors *"
```

e o bloco geral passa a valer para `not path /incorporar/*`, para que a ordem das diretivas `header` não decida
qual política vence. Nas páginas incorporadas, `form-action 'none'`: elas não têm formulários. O risco de
*clickjacking* é baixo porque as páginas só leem dados públicos, sem sessão nem ação com efeito.

### 8.4 Testes e aceite

- Teste do `Caddyfile` na pilha local: `/incorporar/*` com `frame-ancestors *`, demais páginas com `'none'`.
- Aceite: uma página HTML local com o `<iframe>` mostra o gráfico em claro e escuro; sem JavaScript, o gráfico
  aparece com a altura fixa; uma visita incorporada aparece em F0 com a origem da página hospedeira.

---

## 9. F6 — Feeds Atom

### 9.1 Feeds

| Feed | URL | Entradas |
|---|---|---|
| Votações do Plenário | `/feeds/votacoes.xml` | 50 votações mais recentes com `orgao=PLEN` |
| Deputado | `/feeds/deputados/:id.xml` | 50 itens mais recentes entre votos do deputado e proposições de autoria, com `<category term="voto">` ou `"proposicao"` |
| Tema | `/feeds/temas/:tema.xml` | 50 proposições mais recentes do tema (`ordenarPor=apresentacao`) |

Atom 1.0 (RFC 4287) em vez de RSS 2.0: datas em RFC 3339, `id` obrigatório por entrada e conteúdo tipado.

### 9.2 Formato

- `feed/id` e `entry/id`: URIs `tag:` (RFC 4151) com a data fixa da primeira publicação dos feeds, constante
  no código: `tag:{domínio},2026-11-01:votacao/{id}`. O `id` de uma entrada nunca muda.
- `entry/updated`: data da votação ou da apresentação; `feed/updated`: a maior das entradas.
- `entry/title` e `entry/content type="text"`: fatos, no tom das páginas. Ex.: "Votou Sim em PL 1/2024 —
  orientação do partido: Sim; do governo: Não; resultado: aprovada (Plenário, 20/10/2026)".
- `link rel="alternate"` para a página da entrada; `link rel="self"` para o feed.
- Rodapé de cada feed (`subtitle`): fonte, frequência de atualização ("uma carga por dia; a entrada aparece
  depois da carga que a traz") e link para a metodologia.

### 9.3 Implementação

| Arquivo | Conteúdo |
|---|---|
| `app/arquivos/feed.ts` | As três rotas. Valida `id` e `tema` (contra as referências); senão, 404. |
| `app/lib/atom.ts` | Montagem do XML a partir de `{ feed, entradas[] }`, sobre `app/lib/xml.ts` (F3). Função pura, testada. |
| `app/server/*.server.ts` | Reusa as funções existentes (`votacoes`, votos e proposições do deputado, proposições por tema), na versão `obterComCache` (TTL 15 min). |

Resposta: `Content-Type: application/atom+xml; charset=utf-8`, `Cache-Control: public, max-age=900`, `ETag`
e 304 para `If-None-Match` (leitores de feed consultam periodicamente). Descoberta: `MetaPagina feed={…}` emite
`<link rel="alternate" type="application/atom+xml">`, e as páginas mostram o link "Acompanhar (Atom)" com uma
frase que explica o que é um feed.

Nenhuma mudança no backend: as listagens já têm os filtros necessários (`orgao`, `tema`, `ordenarPor`).

### 9.4 Testes e aceite

- `atom.test.ts`: escape, ids estáveis, ordem das entradas, `updated`.
- Aceite: os três feeds passam no validador do W3C (validator.w3.org/feed) e são lidos por um leitor comum.

---

## 10. Plano de entrega

Cada linha é um commit (ou poucos), com a suíte passando, como nas correções de segurança. Backend e
frontend são repositórios separados; a ordem respeita as dependências.

### Fase A — base comum (P/M)

| # | Repo | Entrega | Depende de |
|---|---|---|---|
| A1 | frontend | `NEXO_SITE_URL` em `config.server.ts`, aviso na inicialização, `siteUrl` no root loader | — |
| A2 | frontend | `MetaPagina` só com título e descrição; troca dos 25 `<title>`; `noindex` nas páginas de 6.3 | A1 |
| A3 | frontend | `app/arquivos/` e `robots.ts` (remove `public/robots.txt`) | A1 |
| A4 | frontend | `contarVisita` só para documento e `.data` (2.3) | A3 |
| A5 | frontend | `link-permanente.ts`; Vitest configurado (os `efetivos` entram com F2 e F5, onde são usados) | — |
| A6 | ambos | `NEXO_SITE_URL` no `compose.yaml` (a partir de `NEXO_DOMINIO`); convenções do frontend (`app/arquivos/`, `MetaPagina`, link permanente, testes) no `README` do frontend | A2–A5 |

### Fase B — medição (F0, M)

| # | Repo | Entrega |
|---|---|---|
| B1 | backend | `OrigemVisita`, `PlataformaPreVisualizacao` e testes |
| B2 | backend | V7, portas, adapters, `RegistrarVisitaUsecase` com origem, `RegistrarAcessoArquivoUsecase`, `/interno/acessos` |
| B3 | backend | `/api/sobre/visitas` com origens e acessos (limiar de 5) |
| B4 | frontend | envio do `referer` e `tipo`; `acessos.server.ts`; tabelas em `/sobre` |

A Fase B vem antes de F1–F6 para haver um período de referência sem as funcionalidades novas.

### Fase C — prévia, citação e indexação (F1, F2, F3)

| # | Repo | Entrega |
|---|---|---|
| C1 | backend | `UltimaCarga` com `cargaId`, `origem`, `sha256` (F2) |
| C2 | frontend | `citacao.ts`, `ComoCitar` nas páginas com dados (F2) |
| C3 | frontend | dependências, fontes, `imagem.server.tsx`, rota de imagem, templates por tipo, cache e teto (F1) |
| C4 | frontend | `MetaPagina` completo (Open Graph e Twitter) com as imagens (F1) |
| C5 | backend | `/interno/indice` (F3) |
| C6 | frontend | `sitemap.ts`, `xml.ts`, linha `Sitemap:` no robots (F3) |
| C7 | — | Search Console e Bing (6.4), validações de 4.6 e 6.5 na implantação |

### Fase D — base para download (F4, G)

| # | Repo | Entrega |
|---|---|---|
| D1 | backend | V8, portas, `ArmazenamentoExportacaoDisco`, `ExportacaoAdapter` e o primeiro conjunto (`metricas-deputados`) |
| D2 | backend | demais conjuntos (um commit por conjunto, com o `.sql` e o teste de contagem) |
| D3 | backend | `DadosApi`, exclusão em `CacheHttpFilter`, `DownloadsPorCliente`, `/admin/exportacoes` |
| D4 | backend | gatilho em `SincronizacaoService`; `datapackage.json` |
| D5 | frontend | `/dados` com dicionário, JSON-LD e citação |
| D6 | implantação | volume de exportação no `compose.yaml`; Cache Rule do Cloudflare, se necessária |

### Fase E — incorporação e feeds (F5, F6)

| # | Repo | Entrega |
|---|---|---|
| E1 | frontend | `handle.moldura` no `root.tsx`; `routes/incorporar/` com as três páginas |
| E2 | backend | `Caddyfile` com a política de 8.3 |
| E3 | frontend | `Incorporar` nas páginas de origem; altura por `postMessage` |
| E4 | frontend | `atom.ts`, `feed.ts`, links de descoberta e "Acompanhar (Atom)" |

### Documentação

Junto com cada fase: `arquitetura.md` (pacotes `exportacao`, rotas de arquivo, tabela de erros com o 429 de
downloads), `README` dos dois repositórios (variáveis `NEXO_SITE_URL` e `NEXO_DIRETORIO_EXPORTACAO`) e
`/sobre` (método de cada medida nova de F0 e da base para download).

---

## 11. Decisões

Tomadas em 21/10/2026.

| Id | Decisão | Escolha |
|---|---|---|
| D-1 | Domínio público (`NEXO_SITE_URL`) | `https://nexopub.gfmachado.dev.br`. Ainda não implantado: os passos no Cloudflare, no Search Console e no Bing ficam numa lista para a implantação |
| D-2 | Licença dos dados derivados (F4) e das imagens (F1) | CC BY 4.0, com a Câmara dos Deputados citada como fonte. Conferir os termos de uso dos Dados Abertos da Câmara antes de publicar a base |
| D-3 | Autor nas citações (F2) | NexoPúblico como autor institucional e Gustavo Machado como responsável (`editor` no BibTeX) |
| D-4 | Fornecedor com CPF (F1, F3, F4) | Fora do sitemap, das prévias e dos feeds; CPF mascarado (`***.456.789-**`) na base para download, com o nome mantido. O site continua como está |
| D-5 | Origens das visitas em `/sobre` (F0) | Publicadas, só as com 5 visitas ou mais em 30 dias |
| D-6 | Incorporação por qualquer site (F5) | `frame-ancestors *` (recomendação, sem objeção registrada) |
| D-7 | Texto dos CSVs da base (F4) | Sem alteração, com aviso no dicionário de dados |

## 12. Riscos e limitações

| Risco | Efeito | Mitigação |
|---|---|---|
| Renderização de imagem mais lenta que o previsto (WASM) | 503 nas prévias em picos | Cache em três níveis (LRU, Cloudflare, plataforma); teto de concorrência; medida de p95 em C3 |
| Conteúdo duplicado para buscadores (abas do deputado com conteúdo parecido) | Indexação parcial | Canônico por página; títulos e descrições distintos por aba |
| Base para download usada para republicar sem atribuição | Perda de crédito | Licença com atribuição (D-2), citação pronta e SHA-256 para verificação |
| Referer falsificado infla uma origem | Medida de F0 distorcida | Origem só na primeira página do dia de cada navegador; teto de 500 origens; limiar de publicação |
| Dados corrigidos pela Câmara após uma citação | Citação aponta para valor que mudou | Hash do arquivo na citação e aviso explícito (5.1) |
| Volume das exportações cresce a cada ano | Disco | Uma versão por conjunto e ano; tamanho medido em D1 e registrado no `README` |

---

## 13. Estado da implementação

Implementado em 21/10/2026, nas fases A a E, com um commit por item. Medições na pilha local (notebook, Postgres
e backend em Docker, base de 2025 carregada), sem o Cloudflare.

| Id | Resultado | Medição |
|---|---|---|
| F0 | Origens e acessos em `/sobre` ("De onde vêm as visitas"). | Teto de 500 origens e limiar de 5 visitas cobertos por testes de integração. |
| F1 | Imagens para deputado, votação, proposição, partido, frente, órgão, fornecedor com CNPJ e 13 seções. | Renderização sem cache: mediana 0,16 s, p95 0,18 s (30 deputados); PNG de cerca de 124 KB. |
| F2 | "Como citar" em 19 páginas (detalhes, abas do deputado, análises, gastos, partidos, comparação, `/dados`). | — |
| F3 | Índice interno, `sitemap.xml` e sitemaps por tipo. | 144.569 URLs em 21 arquivos; até 0,55 s por chamada do índice. |
| F4 | Seis conjuntos em `/dados` e `/api/dados`. | Um ano gerado em 3,3 s, 11 MB nos seis arquivos. |
| F5 | Três gráficos incorporáveis e o CSP do Caddy por caminho. | Conferido em página hospedeira (Chrome sem interface) e no Caddy 2.11. |
| F6 | Três feeds Atom com descoberta nas páginas. | XML bem formado; 304 com ETag. |

**Desvios em relação ao texto acima:**
- F0: `OrigemVisita.de(referer)` não recebe o host do site; o servidor do site só envia o Referer externo. O tipo
  'incorporado' é decidido pelo caminho `/incorporar/*`, porque o middleware não conhece o `handle` da rota.
- F1: `satori` fixado na 0.33.5 (22/09/2026), anterior à sequência de 58 versões publicadas em outubro de 2026;
  `fflate` forçado para 0.7.5 (corrige GHSA-px8p-9vwx-vf98; o `satori` só usa `inflateSync`). Fontes de
  `@fontsource/inter` (WOFF) em vez de TTF no repositório. Votação simbólica sai sem placar.
- F2: listagens de busca (votações, proposições, órgãos, agenda, frentes, deputados) ficam sem "Como citar": o
  período padrão delas é aplicado pela API e não volta na resposta, então o link permanente não poderia fixá-lo.
- F3: `obterComCache` ganhou teto de 1000 entradas, porque imagens, feeds e gráficos incorporados usam ids da URL
  como chave.
- F4: seis conjuntos, não cinco. A orientação do partido não vai em `votos`: a Câmara publica a orientação por
  bancada, e partidos em bloco seguem a do bloco; o conjunto `orientacoes` traz as orientações como publicadas.
  `despesas` não tem identificador de lançamento: o id interno muda a cada recarga do ano.
- F5: o gráfico do deputado é "gastos por categoria no ano", porque a API não tem série mensal por deputado. Na
  revisão, a descrição da série mensal em `/gastos` foi corrigida: é por mês de competência, não pela data do
  documento fiscal.
- F6: o feed de votações pede explicitamente o último ano (o padrão da listagem é 90 dias, o que deixaria o feed
  vazio em recessos). Data e hora sem fuso da Câmara são tratadas como horário de Brasília.

**Fora do código:** os passos de Cloudflare, buscadores e conferências externas estão em
`implantacao/README.md`, seção 10.

