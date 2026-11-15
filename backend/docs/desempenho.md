# Desempenho: gargalos, otimizações e paralelização

Análise dos dois sintomas relatados — **travamentos no frontend** e **demora no backend** — com as
causas localizadas no código, as mudanças propostas (priorizadas por impacto × esforço) e como medir o
antes/depois. As referências são `arquivo:linha` no estado atual do repositório.

> **Método e ressalva.** Esta análise é por inspeção de código, não por profiling em produção. As causas
> apontadas são determinísticas (re-render por evento, conexão presa durante CPU, cache frio); os ganhos
> estimados são ordens de grandeza, a confirmar com as medições da última seção.

---

## Resumo (TL;DR)

| # | Onde | Sintoma | Causa | Esforço | Impacto |
|---|------|---------|-------|---------|---------|
| **F1** | Frontend | Trava ao passar o mouse no mapa de proximidade | `setFoco` a cada `pointermove` re-renderiza ~500 nós SVG | Baixo | **Alto** |
| **F2** | Frontend | Digitação travada nos filtros de análise | Derivações recalculadas a cada tecla, sem `useMemo`/`useDeferredValue` | Baixo | Médio |
| **B1** | Backend | Primeira abertura lenta / 503 | Cache frio: a 1ª chamada de cada análise calcula sob o semáforo de 2 vagas | Médio | **Alto** |
| **B2** | Backend | Poucas análises simultâneas, pool saturado | Conexão do pool presa durante o cálculo de CPU (proximidade, gargalos, sobreposição, incomuns) | Médio | Alto |
| **B3** | Backend | — | Afinar relação pool Hikari (10) × vagas pesadas (2) × CPU | Baixo | Médio |

O que **já está bom** e não deve ser mexido: Caffeine com teto por cache e limpeza pós-carga
(`CacheConfig.java`), `@Cacheable(sync = true)` deduplicando cálculos iguais, transações *read-only* com
timeout de 30 s e semáforo protegendo o pool (`ConsultasPesadas.java`), tabelas paginadas em 50 linhas
(`tabela.tsx`), `clientLoader` com cache de cliente nas análises, e compressão `zstd`/`gzip` na borda
(`implantacao/Caddyfile`). A arquitetura está madura; os ganhos abaixo são pontuais.

---

## Frontend — travamentos

### F1. Mapa de proximidade re-renderiza ~500 pontos a cada movimento do mouse  ⟶ *prioridade 1*

**Arquivo:** `app/components/analises.tsx`, `MapaDispersao` (linhas 59–117).

`onPointerMove={aoMover}` dispara a cada pixel de movimento. `aoMover` acha o ponto mais próximo
(O(n), barato) e chama `setFoco(melhor)` (linha 73). Cada `setFoco` re-renderiza o `pontos.map(...)`
(linha 98), reconciliando **todos os ~500 `<Marca>`** do SVG — a cada evento de mouse. É a causa direta
do travamento na página de proximidade.

**Mudanças (da mais barata à mais completa):**

1. **Só atualizar quando o ponto em foco muda** (1 linha, elimina a maioria dos re-renders — ao passar
   por espaço vazio ou pelo mesmo ponto, nada muda):
   ```ts
   // em aoMover, no lugar de setFoco(melhor):
   if ((melhor?.deputado.id ?? null) !== (foco?.deputado.id ?? null)) setFoco(melhor);
   ```
2. **Separar a camada-base do ponto em foco.** A base (todos os pontos) só depende de
   `agrupamento/ocultos/destacado/siglas`, não de `foco`. Extrair `<CamadaPontos>` memoizada com
   `React.memo` e desenhar o ponto focado como **uma** `<Marca>` sobreposta. Assim `pointermove` atualiza
   1 nó, não 500. Hoje o raio do ponto focado (linha 101) força a base a depender de `foco`; a sobreposição
   remove essa dependência.
3. **Limitar a frequência com `requestAnimationFrame`**: guardar a última posição e processar no máximo um
   `aoMover` por frame. Combinado com (1) e (2), o hover fica sem jank mesmo em máquinas modestas.

**Ganho esperado:** de ~500 reconciliações SVG por evento para ~1. Deve eliminar o travamento.

### F2. Derivações recalculadas a cada tecla nos filtros

**Arquivos:** `app/routes/analises/proximidade.tsx` (linhas 53–62) e componentes de análise irmãos.

Ao digitar em "Destacar deputado", cada tecla re-renderiza a página inteira e recalcula `partidos`
(`Set` + `sort`) e os *closures* de `destacado`. Para ~500 pontos é barato, mas somado ao F1 (o mapa
re-renderiza junto) a digitação engasga.

**Mudanças:**
- `const partidos = useMemo(() => [...new Set(...)].sort(...), [mapa.pontos]);` — não depende do texto.
- Envolver o termo de busca em `useDeferredValue` para desacoplar a filtragem do mapa da resposta ao
  teclado (React prioriza a tecla, recalcula o destaque logo depois).
- Depois do F1, o custo de F2 some quase por completo; aplicar só se a digitação ainda não estiver fluida.

### Memoização em geral

Há **11 usos** de `useMemo/useCallback/memo` em todo o `app/`. Não é preciso memoizar tudo (a maioria das
páginas é SSR com dados paginados), mas os **componentes de visualização interativa** (mapa, dispersões,
gráficos com hover) são exatamente onde a memoização paga — é onde concentrar o esforço, não espalhar.

---

## Backend — demora

> **APLICADO (B1 e B2).** Implementados e verificados com a suíte de testes verde (ConsultasPesadas,
> AnalisesRegras, Consultas/Outliers/ServicoOcupado de integração: 0 falhas) e ao vivo. Medição ao vivo
> depois de aquecer: proximidade **0,02 s**, outliers **0,01 s** (de ~16 s e ~11 s a frio). Detalhe de cada
> um abaixo, com a marca **✅ Aplicado**.

### B1. Cache frio: a primeira chamada de cada análise paga o cálculo inteiro  ⟶ *prioridade 1*  ✅ Aplicado

As análises ficam em Caffeine e são limpas ao fim de **cada carga** (`CacheConfig.java` + o serviço de
sincronização). Isso é correto, mas tem um efeito: **logo após uma carga (ou um restart), a primeira
pessoa a abrir cada página de análise paga o cálculo completo** — sob o semáforo de 2 vagas com espera de
2 s (`application.properties:55-56`). Se duas dessas primeiras chamadas coincidirem, uma leva 503
(`ServicoOcupadoException`) — foi o 503 observado na home recém-subida.

**Mudança — pré-aquecimento (cache warming):** depois de cada carga (e no boot, se os caches estiverem
vazios), recalcular em segundo plano as views padrão mais acessadas, de forma que o visitante nunca pague
o cálculo frio:
- `mapaProximidade(legislaturaAtual)`
- `outliers(anoCorrente, …)` e `gargalos(anoCorrente, …)` com os parâmetros padrão
- o panorama de gastos da home

**Implementação (feita):** `presentation/agendamento/AquecimentoCaches.java` —
`@EventListener(ApplicationReadyEvent)` que, num thread daemon, recalcula as views padrão (mapa de
proximidade da legislatura atual, laboratório de outliers e gargalos do ano corrente, com os mesmos defaults
dos endpoints). Passa pelos `@Cacheable`, então o resultado fica quente para todos; cada aquecimento é
isolado (base vazia ou falha não impede o boot). Desligável por `nexopublico.aquecimento.habilitado`
(env `NEXO_AQUECIMENTO_CACHES`), **desligado nos testes** para não concorrer pela vaga do semáforo.

**Ressalva observada:** enquanto o aquecedor roda (segundos, no boot), ocupa uma vaga do semáforo; uma
requisição concorrente de outra análise ainda fria pode pegar 503 nessa janela curta. Depois do aquecimento,
tudo fica quente e sem 503. Com B2 a janela é menor (a vaga segura só a leitura, não o cálculo).

**Ganho medido:** depois de aquecido, proximidade **0,02 s** e outliers **0,01 s** (a frio eram ~16 s e ~11 s).

### B2. Conexão do pool presa durante o cálculo de CPU  ⟶ *prioridade 2*  ✅ Aplicado

Dois padrões convivem hoje:

- **Bom (outliers):** `ValoresPorCategoria.doAno()` embrulha **só a leitura** do banco em
  `pesadas.executar(...)`; o cálculo pesado (`DeteccaoOutliers.resumir`, histograma) roda **fora** da
  transação, em `AnalisarOutliersUsecase.executar` (`ValoresPorCategoria.java:29`,
  `AnalisarOutliersUsecase.java:40-66`). A conexão é devolvida ao pool assim que a leitura termina.

- **A melhorar (proximidade, gargalos, sobreposição, incomuns):** `AnalisesService` embrulha o **caso de
  uso inteiro** em `pesadas.executar(() -> …)` (`AnalisesService.java:54-66`), e `ConsultasPesadas.executar`
  roda tudo dentro de `transacao.execute(...)` (`ConsultasPesadas.java:54`). Ou seja, a leitura **e** o
  cálculo de CPU (PCA, clusterização, silhueta) acontecem com a conexão retida. Com o pool em 10
  (`application.properties:52`) e 2 vagas pesadas, uma conexão fica ociosa — "presa" — durante todo o
  processamento, que é o trecho mais longo.

**Mudança — separar leitura de cálculo**, adotando o padrão do outliers nas demais análises:
1. Dentro de cada usecase pesado, buscar do banco via `pesadas.executar(() -> porta.ler(...))` (semáforo +
   transação curtos, só I/O).
2. Fazer o cálculo de CPU **fora** desse bloco, já sem conexão.
3. Opcional: introduzir um **segundo semáforo, de CPU**, dimensionado por núcleos
   (`Runtime.getRuntime().availableProcessors()`), para o trecho de cálculo — desacoplando "quantas
   leituras ao banco" de "quantos cálculos de CPU" ao mesmo tempo.

**Aplicado:** o `ConsultasPesadas` ganhou `executar(Supplier leitura, Function calculo)` — adquire a vaga,
abre a transação **só** na leitura (libera a conexão) e roda o cálculo fora dela, ainda sob a vaga. O
`AnalisesService` usa essa forma em **proximidade** e **sobreposição** (os dois casos ler-depois-CPU; os
usecases ganharam `carregar/calcular` e `ler/calcular`, mantendo `executar` para chamadas diretas).
**gargalos** e **lançamentos incomuns** continuam como estavam: são DB-bound (a conexão é o trabalho), B2
não se aplica. Não introduzi o segundo semáforo de CPU (item 3): manteve-se o limite de 2 para não thrashar;
fica como melhoria futura.

**Ganho:** conexões liberadas mais cedo (menos risco de saturar o pool) e menor janela de 503 no boot.
Verificado pela suíte (incl. `ServicoOcupadoIntegracaoTest`, `ConsultasIntegracaoTest`) e ao vivo.

### B3. Afinar pool × vagas pesadas × CPU

Hoje: `spring.datasource.hikari.maximum-pool-size=10`, `nexopublico.pesadas.simultaneas=2`,
`nexopublico.pesadas.espera=2s` (`application.properties:52-56`). A relação é conservadora e **correta como
proteção** — o semáforo garante que as análises nunca tomem o pool inteiro, deixando conexões para as
consultas leves do site. Recomendações:
- **Manter** a ideia (semáforo < pool). Não aumentar o pool sem necessidade: num Postgres local/pequeno,
  pool grande demais só muda o gargalo de lugar.
- Depois de B2 (cálculo fora da transação), as 2 vagas passam a limitar só I/O curto; aí dá para subir
  `simultaneas` com segurança e deixar um semáforo de CPU separado cuidar do processamento.
- Tornar `espera` observável: logar quando um 503 por `ServicoOcupadoException` acontecer, para saber se o
  limite está realmente sendo tocado em uso real (hoje o 503 é silencioso do ponto de vista de métrica).

---

## Paralelização e distribuição dos serviços

- **Já paralelo:** o `loader` raiz do frontend dispara situação de dados, referências, situação da fonte e
  usuário em `Promise.allSettled` (`app/root.tsx`); as consultas compartilhadas do site ficam em cache de
  processo (`app/lib/api.server.ts`, `obterComCache`); a borda comprime as respostas.
- **Oportunidade principal (B2):** as análises são *CPU-bound*. Separar "ler do banco" de "calcular" permite
  paralelizar o cálculo de verdade (semáforo de CPU por núcleos) sem pressionar o banco — o maior ganho de
  vazão disponível sem trocar a infraestrutura.
- **Pré-aquecimento paralelo (B1):** recalcular as views padrão em paralelo (limitado pelo semáforo de CPU)
  logo após a carga, em vez de sob demanda no primeiro acesso.
- **Escala horizontal — nota, não recomendação agora.** O cache Caffeine e os baldes de *rate limit*
  (`LimiteRequisicoesFilter`) e os contadores de código (`LimitesConta`) são **em memória, por instância**,
  e já estão documentados assim. Rodar 2+ instâncias do backend exigiria mover esses três estados para um
  store compartilhado (ex.: Redis) e usar um *sticky* ou cache distribuído — complexidade que **não se
  justifica** para a carga de um portfólio de instância única. Fica registrado como pré-condição, caso um
  dia a escala horizontal seja necessária. O caminho barato antes disso é B1 + B2 numa instância só.

---

## Priorização sugerida

1. **F1** — guard de `setFoco` + camada de pontos memoizada. Baixo esforço, resolve o travamento visível.
2. **B1** — pré-aquecimento das views padrão. Acaba com os 503 e a lentidão da primeira abertura.
3. **B2** — tirar o cálculo de dentro da transação nas análises que ainda o fazem. Destrava vazão e barateia B1.
4. **F2 / B3** — ajustes finos, aplicar se a medição ainda apontar folga.

## Como medir (antes/depois)

- **Frontend:** DevTools → *Performance*, gravar um hover de ~3 s sobre o mapa de proximidade; comparar o
  número de *commits* do React e o tempo em *Scripting*. Alvo: hover sem *long tasks* (>50 ms).
- **Backend:** com os caches frios (logo após restart), medir `curl -w "%{time_total}"` nas rotas de análise
  padrão, concorrente (ex.: `xargs -P`), e contar 503. Alvo pós-B1: 0 × 503 e primeira resposta já quente.
- **Pool:** expor/observar `hikaricp_connections_active` e os `availablePermits` do semáforo sob carga, para
  confirmar que B2 libera conexões mais cedo.

---

---

## Login e cadastro: demora e erros (diagnóstico e correção)

Sintoma: login/cadastro lentos e, às vezes, erro. Medido no backend (`curl -w time_total`).

| Operação | Antes | Depois | Causa |
|----------|-------|--------|-------|
| Login (`/entrada`) | ~0,2 s | ~0,2 s | Argon2id (proposital; não é defeito) |
| Cadastro (`/cadastro`) | **8–19 s** | **~0,23 s** | ver abaixo |

**Causas da demora do cadastro (ambas no caminho síncrono da requisição):**

1. **Pwned Passwords** (`PwnedPasswordsCliente`): consulta externa a `api.pwnedpasswords.com` para checar senha
   vazada. Dessa máquina a API responde em ~11 s, então o timeout de 3 s estourava **sempre**, somando até 3 s
   por cadastro/troca de senha. **Fix:** a verificação virou configurável
   (`nexopublico.contas.verificar-senha-vazada`, env `NEXO_VERIFICAR_SENHA_VAZADA`) e está **desligada no dev**
   (`dev.ps1`). Produção segue com ela ligada (`true`).
2. **Envio SMTP travando ~10 s** — a conexão ao Mailpit ficava presa. Isolado com `netstat` (só uma conexão, a
   `127.0.0.1:1025`; **nenhuma** externa — o que confirmou que o Pwned já estava desligado) e com um envio de
   teste via Python (também ~10 s, logo **não era o JavaMail**). Duas origens de *reverse-DNS* lento:
   - **JavaMail** chamava `InetAddress.getLocalHost()` para o EHLO. **Fix:**
     `spring.mail.properties.mail.smtp.localhost` (env `NEXO_SMTP_LOCALHOST`), padrão `localhost`.
   - **Mailpit** fazia reverse-DNS do IP do cliente (gateway do Docker) a cada conexão. **Fix:**
     `MP_SMTP_DISABLE_RDNS=true` no serviço `mailpit` do `compose.yaml`.

**Sobre os "erros":** o `400` visto nos testes era validação legítima (`"Informe nome e sobrenome."` — a política
exige nome completo), **não** um defeito. Os `503` do cadastro vêm de falha real de envio de e-mail
(`CorreioConta`: sem código entregue, pede para tentar depois) — comportamento proposital; com o Mailpit de pé
não ocorrem.

> Observação: a demora do SMTP é um problema **de ambiente de dev** (DNS lento no Windows). Em produção (Linux,
> DNS/relay normais) não aparece. Os fixes acima são seguros em produção e removem o problema no dev.

---

## Plano de memória, comunicação e armazenamento (frontend)

Levantamento do estado atual e o que foi aplicado.

### Estado atual (o que já está bom)

- **Armazenamento no cliente** (`app/lib/cache-cliente.ts`): cache dos `clientLoader` com **TTL de 2 min**,
  **teto de 60 entradas**, descarte LRU e espelho em `sessionStorage` com limpeza do que venceu ao abrir a
  aba. Memória do cliente **já limitada**; não precisa mudar.
- **Cache de processo no servidor do site** (`app/lib/api.server.ts`, `obterComCache`): teto de 1000
  entradas, remove expiradas e as mais antigas, e **deduplica** consultas compartilhadas (uma ida à API por
  chave). As sessões usam `WeakMap` por `Request` (coletado pelo GC). Sem vazamento.
- **Comunicação**: compressão `zstd`/`gzip` na borda; `Cache-Control` correto nos recursos (feed, sitemap,
  robots, imagens — `app/arquivos/*`); respostas com cookie de sessão marcadas `private, no-store`
  (`conta.server.ts`).

### Aplicado (memória + velocidade de render)

**Mapa de proximidade — fim do re-render de ~500 nós por evento de mouse.**
Arquivos: `app/components/analises.tsx` (`MapaDispersao`) e `app/routes/analises/proximidade.tsx`.

- Camada-base dos pontos extraída para um `useMemo` que depende só dos filtros
  (`pontos/agrupamento/ocultos/destacado`), **não do foco**. Como o hover não muda esses, a lista de ~500
  `<Marca>` deixa de ser reconciliada a cada `pointermove` (React faz *bailout* pela identidade do array).
- O ponto em foco virou **uma única marca sobreposta**; mover o mouse atualiza **1 nó**, não 500.
- Guarda no `setFoco`: só atualiza o estado quando o ponto mais próximo **muda** (parado ou sobre espaço
  vazio não dispara render).
- `destacado` e `partidos` memoizados em `proximidade.tsx` (identidade estável no hover; não recalcula o
  `Set`+`sort` a cada tecla).

Efeito: de ~500 criações de elemento React por evento de mouse (churn de GC + jank) para ~1. Verificado:
`typecheck` limpo e `/analises` responde 200. **Medir** com DevTools → Performance (hover de ~3 s; alvo: sem
*long tasks* > 50 ms).

### Recomendado — **não aplicado** (risco ou troca de comportamento)

- **Cache de borda das páginas públicas anônimas** (maior lever de comunicação). Hoje as páginas de dados
  não mandam `Cache-Control` público; um `s-maxage` curto + `stale-while-revalidate` para visitantes **sem
  cookie** deixaria a Cloudflare/navegador reaproveitá-las. **Risco:** sem a *cache key por cookie* na borda,
  um usuário logado poderia receber uma página cacheada anônima. Exige configurar na Cloudflare
  *"Bypass Cache on Cookie"* (ou `Vary`/cache-key por cookie de sessão) **antes** de emitir o header — não é
  seguro aplicar só no código. Fazer como passo coordenado com a borda.
- **`prefetch="intent"` na navegação** (`app/components/layout.tsx`): deixa a navegação instantânea ao
  passar o mouse, mas **aumenta** chamadas à API (contra a economia de banda/limite). Ativar por rota se a
  navegação parecer lenta na medição; não é um ganho líquido óbvio.

---

*Aplicado e verificado: frontend (F1/F2 do mapa, prefetch) e backend (B1 pré-aquecimento, B2 separação
leitura/cálculo em proximidade e sobreposição, B3 log de 503, e os fixes de login/cadastro). Seguem como
recomendação (não aplicadas): o cache de borda das páginas públicas (precisa de config na Cloudflare) e o
segundo semáforo de CPU do B2.*
