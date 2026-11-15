# NexoPúblico — especificação: contas, alertas, relatórios com IA e infraestrutura de menor custo

Este documento especifica as funcionalidades que exigem identificar o usuário (conta, alertas por e-mail, chave
de API pessoal), os relatórios gerados com um modelo de linguagem usando a chave de API do próprio usuário, e a
infraestrutura mínima para colocar o NexoPúblico no ar com o menor custo mensal. Segue
[`arquitetura.md`](arquitetura.md) (camadas, nomes, checklist de endpoint) e as convenções do frontend
(`nexopublico-frontend/README.md`). Complementa [`spec-circulacao.md`](spec-circulacao.md), cuja seção 1.2 deixava
contas fora do escopo; esta especificação revê essa decisão e diz o que muda.

Estado: aprovado em 21/10/2026, com as decisões da seção 10. Implementados em 22/10/2026: C1, C2, C3 e C4 (código e
testes; em produção depois da implantação, I0). Diferenças da implementação em relação a esta especificação: a
novidade dos alertas é detectada pelo identificador interno, e não pelo `carga_id` (4.3; ver `arquitetura.md`); o
link de descadastro usa um token HMAC recalculado, sem coluna `token_descadastro` (4.5); os relatórios não usam o
*fallback* do lado do servidor (6.6): uma recusa é mostrada como tal. Preços de terceiros são estimativas de outubro de 2026
e devem ser conferidos antes de contratar.

---

## 0. Resumo

| Id | Funcionalidade | Benefício para o usuário | Custo mensal para o projeto | Esforço |
|---|---|---|---|---|
| I0 | Infraestrutura de menor custo | Site no ar, com backup fora do servidor | um servidor virtual (cerca de € 4–6); o resto em planos gratuitos | M |
| C1 | Conta: e-mail único e senha; código de 6 dígitos no cadastro (e em recuperação, troca de e-mail e exclusão) | Identidade para os recursos abaixo | zero além do e-mail transacional (plano gratuito) | G |
| C2 | Alertas e resumo por e-mail | Saber de votos, tramitações e proposições novas do que segue, sem voltar ao site | idem | G |
| C3 | Chave de API pessoal | Limite de requisições próprio, sem depender do IP | zero | P |
| C4 | Relatórios com IA (chave do próprio usuário) | Relatórios sob medida a partir dos dados escolhidos | zero: o usuário paga o provedor com a própria chave | G |
| C5 | Atração de usuários | — | zero (tempo) | contínuo |

Esforço: **P** até 1 dia; **M** 2 a 4 dias; **G** 5 dias ou mais. Estimativas.

Ordem decidida (seção 9, decisão D-5): I0 → C1 → C2 → C4 → C3.

---

## 1. Objetivo, escopo e princípios

### 1.1 Objetivo

Dar a quem usa o site com frequência um motivo para voltar (alertas), uma forma de usar a API sem esbarrar no
limite por IP (chave pessoal) e uma forma de produzir textos a partir dos dados com um modelo de linguagem
(relatórios com IA), sem aumentar o custo fixo do projeto além de um servidor.

### 1.2 Fora do escopo

- Login social (Google, GitHub): mais dependências e dados de terceiros; pode vir depois.
- Pagamento, planos ou cotas pagas.
- Chave de IA do projeto (o NexoPúblico pagando o modelo): o custo cresceria com o uso. Só a chave do usuário.
- Provedores de IA além da Anthropic na primeira versão (seção 6.9).
- Comentários públicos, perfis públicos ou qualquer conteúdo de usuário visível a outros.

### 1.3 Princípios

1. **Quem não tem conta não perde nada.** Consultar, citar, baixar, incorporar e assinar feeds continuam sem
   login. A conta só acrescenta o que exige identificar a pessoa.
2. **Dados pessoais mínimos.** E-mail, hash da senha e o que a pessoa segue. Nenhum nome, telefone ou documento.
   Nenhum dado de navegação ligado à conta.
3. **A chave de IA do usuário nunca chega ao servidor.** A chamada ao modelo sai do navegador do usuário
   (seção 6.2).
4. **Custo fixo de um servidor.** Todo serviço externo tem plano gratuito suficiente para o volume inicial, e cada
   limite gratuito tem um teto no código que impede ultrapassá-lo sem decisão (seção 2.4).
5. **Tom científico também nos e-mails e relatórios.** Fatos com data e fonte; nenhuma avaliação de pessoas. O
   texto gerado por IA é identificado como tal, com os dados e o pedido que o originaram.
6. **Funciona sem JavaScript onde não houver motivo contrário.** Cadastro, entrada, alertas e chave de API são
   formulários. Os relatórios com IA exigem JavaScript, porque a chamada sai do navegador.

---

## 2. Decisões transversais

### 2.1 Infraestrutura de menor custo (I0)

Hoje o projeto tem o domínio `gfmachado.dev.br` e a configuração inicial do Cloudflare. O `implantacao/README.md`
já descreve um servidor único com Docker Compose (Postgres, backend, frontend, Caddy) atrás do Cloudflare. O que
falta contratar ou configurar:

| Necessidade | Recomendação | Alternativas | Custo estimado | Limite que importa |
|---|---|---|---|---|
| **Servidor** (Postgres, backend, frontend, Caddy, cargas) | **Escolhido (D-1): Hetzner CAX11** (ARM, 2 vCPU, 4 GB de RAM, 40 GB de disco) | Oracle Cloud Always Free (ARM, gratuito, sujeito a disponibilidade e recuperação de instâncias ociosas); Contabo; DigitalOcean (mais caro) | € 4–6/mês | memória: os limites do `compose.yaml` somam 2 GB; o Postgres e o sistema ficam com o restante |
| **DNS, TLS de borda, CDN, proteção** | Cloudflare Free (já existe) | — | 0 | regras de cache e de limite contadas no plano gratuito |
| **E-mail transacional** (códigos, alertas) | **Escolhido (D-2): Brevo**, plano gratuito | Resend (gratuito com limite diário menor); Amazon SES (mais barato em volume, exige conta AWS e saída do sandbox) | 0 no início | o plano gratuito tem teto diário de envios: o código respeita um teto configurável abaixo dele (2.4) |
| **Receber e-mail** (contato, privacidade) | Cloudflare Email Routing: `contato@` e `privacidade@` encaminhados para a caixa pessoal | — | 0 | só recebe e encaminha |
| **Backup fora do servidor** | **Escolhido (D-3): Cloudflare R2** com `rclone` | Backblaze B2; armazenamento do próprio provedor da VPS | 0 dentro da franquia gratuita (10 GB) | um `pg_dump -Fc` da base inteira medido em centenas de MB; 14 cópias cabem |
| **Monitoramento de disponibilidade** | UptimeRobot (gratuito) para `/` e `/api/sobre/fonte` | Better Stack; Healthchecks.io para o cron de backup | 0 | intervalo de 5 min no plano gratuito |
| **Código e imagens** | GitHub; build das imagens no próprio servidor (`docker compose build`) | GitHub Actions + GHCR | 0 | build no servidor usa a memória dele: fazer fora do horário das cargas |
| **Modelo de linguagem** | Chave do usuário (C4) | — | 0 para o projeto | — |

**Total estimado: o valor da VPS (cerca de € 4–6 por mês) mais a renovação anual do domínio.**

Disco: o README mede 1,54 GB de banco (2,5 GB com WAL) com 9 anos carregados, cerca de 2 GB de arquivos brutos e
11 MB por ano na base para download. Com imagens Docker e 14 dias de backup local, 40 GB bastam; o README sugere
80 GB por folga, o que só muda o custo se o plano de 40 GB não existir no provedor escolhido.

ARM (CAX11, escolhido) é mais barato e todas as imagens usadas (`eclipse-temurin`, `node:24-alpine`, `postgres:18`,
`caddy:2`) existem para arm64. O build tem de ser feito na própria máquina ou com `docker buildx` para arm64.

Configuração necessária no DNS do Cloudflare para o e-mail: registros SPF, DKIM (fornecidos pelo serviço de envio)
e DMARC (`p=quarantine` depois de um período em `p=none`) para o domínio usado como remetente (ex.:
`nao-responda@nexopub.gfmachado.dev.br`). Sem eles, os códigos caem no spam.

### 2.2 Esquema de dados `conta`

Dados de usuários ficam num esquema próprio, `conta`, separado de `core` (dados da Câmara), `leitura` (agregados) e
`controle` (cargas, visitas). Isso permite:

- conceder a `nexopublico_app` só as permissões necessárias nesse esquema;
- excluir ou exportar tudo de um usuário com consultas restritas a um esquema;
- fazer backup separado, se necessário (o `pg_dump` padrão inclui todos).

### 2.3 Sessão: o servidor do site intermedeia

O navegador nunca fala com a API como usuário logado; fala com o servidor do site (padrão *backend for frontend*),
que guarda a sessão num cookie e chama o backend com a credencial INTERNO e o identificador do usuário.

- **Cookie:** `__Host-nexo_sessao`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, sem `Domain`. Valor: token
  aleatório de 32 bytes (base64url). Só quem está logado recebe esse cookie.
- **Servidor:** guarda só o SHA-256 do token (`conta.sessao`), com validade de 30 dias renovada pelo uso e
  revogável (sair, sair de todos os dispositivos, troca de senha).
- **CSRF:** formulários POST com `SameSite=Lax` e verificação do cabeçalho `Origin` (igual a `NEXO_SITE_URL`) em
  toda action; sem `Origin`, conferir `Referer`; sem os dois, recusar.
- **Cache:** respostas a quem está logado saem com `Cache-Control: private, no-store`. As consultas compartilhadas
  (`obterComCache`) continuam iguais, porque não dependem do usuário.
- **Texto do site:** a página Sobre hoje diz "sem cookies". Passa a dizer: "sem cookies para quem não tem conta;
  quem entra recebe um cookie de sessão, usado só para manter a entrada".

### 2.4 E-mail transacional e tetos

- **Porta** `EnvioEmailPorta` (`core/port`), implementada em `infrastructure/email` com o `spring-boot-starter-mail`
  (já no `pom.xml`) por SMTP do serviço escolhido. Trocar de serviço é trocar quatro variáveis
  (`NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA`).
- **Teto diário global** (`NEXO_EMAIL_TETO_DIARIO`, padrão 250, abaixo do plano gratuito): acima dele, códigos de
  cadastro e entrada continuam (prioridade), e alertas ficam para o dia seguinte. Se nem os códigos couberem, o
  formulário responde 503 com o texto "envio de códigos temporariamente indisponível" e `Retry-After`.
- **Registro** de cada envio em `conta.envio_email` (tipo, data, situação), sem o conteúdo, para o teto e para
  investigar entregas.
- **Formato:** texto simples e HTML mínimo; remetente `NexoPúblico <nao-responda@…>`; cabeçalhos
  `List-Unsubscribe` e `List-Unsubscribe-Post` nos alertas.

### 2.5 Proteção contra abuso

| Ponto | Limite | Por quê |
|---|---|---|
| Pedidos de código (cadastro, recuperação, troca de e-mail, exclusão) por e-mail | 5 por hora, intervalo mínimo de 60 s | impede usar o site para encher a caixa de terceiros |
| Pedidos de código por IP (/64 no IPv6) | 20 por hora | idem, com e-mails diferentes |
| Tentativas de senha por conta | 10 por 15 min, depois espera crescente | adivinhação de senha; sem código na entrada (D-4), este limite e a recusa de senhas vazadas são a proteção principal |
| Tentativas de senha por IP | 30 por 15 min, somando todas as contas | tentativa da mesma senha em muitas contas |
| Tentativas de código | 5 por código; o código é invalidado | 6 dígitos = 1 milhão de combinações |
| Cadastros por IP | 5 por dia | contas em massa |
| Respostas | iguais para e-mail cadastrado ou não ("se houver uma conta com este e-mail, enviamos um código") | não revelar quem tem conta |

Os contadores ficam em memória (Caffeine), como `PedidosPorCliente`; os de tentativas de senha e de código ficam
no banco, porque precisam sobreviver a reinícios.

### 2.6 LGPD

- **Base legal:** execução de contrato (a conta e o que ela oferece) e consentimento para os alertas (opt-in por
  item seguido e para o resumo semanal).
- **Página `/privacidade`:** quais dados, para quê, por quanto tempo, com quem são compartilhados (o serviço de
  e-mail; nos relatórios com IA, os dados vão do navegador do usuário para o provedor de IA, sob a conta do
  próprio usuário), direitos e contato (`privacidade@`).
- **Direitos no próprio site:** exportar os dados (JSON) e excluir a conta. A exclusão apaga usuário, sessões,
  seguimentos, chaves e relatórios salvos na hora; os registros de envio de e-mail ficam sem o vínculo com o
  usuário por 90 dias (prova de envio) e depois são apagados.
- **Retenção:** cadastro não confirmado em 24 h é apagado; códigos expirados, em 24 h; sessões expiradas, em 7
  dias; conta sem entrada há 12 meses (decisão D-7) recebe aviso por e-mail e é excluída 30 dias depois, se não
  houver nova entrada.
- **Controlador:** o responsável pelo projeto (pessoa física); o texto deve dizer isso.

---

## 3. C1 — Conta

### 3.1 Fluxos

**Cadastro**
1. `/cadastro`: e-mail, senha (duas vezes) e aceite da política de privacidade.
2. O servidor guarda um cadastro pendente (`conta.cadastro_pendente`: e-mail normalizado, hash da senha, hash do
   código, validade) e envia o código. Se o e-mail já tem conta, envia um e-mail avisando ("alguém tentou criar
   uma conta com este e-mail; se foi você, entre ou recupere a senha"), e a tela mostra a mesma mensagem dos dois
   casos.
3. `/cadastro/confirmar`: o código de 6 dígitos. Certo dentro de 10 minutos e de 5 tentativas: cria o usuário,
   abre a sessão e leva a `/conta`.

**Entrada** (decisão D-4: código só no cadastro)
1. `/entrar`: e-mail e senha. Senha errada ou conta inexistente: a mesma mensagem.
2. Senha certa: abre a sessão. Sem código: a proteção é a política de senha (3.2), a recusa de senhas vazadas e os
   limites de tentativas por conta e por IP (2.5).
3. Na página `/conta`, a lista de sessões ativas (navegador, data) permite encerrar qualquer uma; trocar a senha
   encerra todas.

**Recuperar senha:** e-mail → código → nova senha → todas as sessões encerradas.

**Trocar e-mail:** senha atual + novo e-mail → código enviado ao novo → troca; aviso enviado ao antigo.

**Excluir conta:** senha + código → exclusão imediata (2.6).

```mermaid
sequenceDiagram
    autonumber
    participant N as Navegador
    participant S as Servidor do site
    participant B as Backend (/interno/conta)
    participant E as Serviço de e-mail

    N->>S: POST /cadastro (e-mail, senha)
    S->>B: POST /interno/conta/cadastro (credencial INTERNO, IP)
    B->>B: limites, política de senha, senha vazada?
    B->>E: código de 6 dígitos (ou aviso, se o e-mail já tem conta)
    S-->>N: /cadastro/confirmar
    N->>S: POST /cadastro/confirmar (código)
    S->>B: POST /interno/conta/cadastro/confirmar
    B-->>S: usuário criado, sessão (token)
    S-->>N: Set-Cookie __Host-nexo_sessao
    Note over N,B: Entradas seguintes: e-mail e senha, sem código.
```

### 3.2 Regras

- **E-mail único:** normalizado (sem espaços nas pontas, domínio em minúsculas; a parte local é mantida como
  digitada, porque alguns provedores diferenciam maiúsculas) e comparado sem diferenciar maiúsculas
  (`citext` ou índice único em `lower(email)`).
- **Senha:** mínimo de 10 caracteres, máximo de 128, sem regras de composição (NIST SP 800-63B). Recusada se
  aparecer em listas de senhas vazadas (consulta por k-anonimato à Pwned Passwords: só os 5 primeiros caracteres do
  SHA-1 saem do servidor). Hash com Argon2id (`Argon2PasswordEncoder` do Spring Security; parâmetros medidos para
  cerca de 100 ms na VPS).
- **Código:** 6 dígitos sorteados com `SecureRandom` (000000–999999), guardado como HMAC-SHA-256 com segredo do
  servidor (`NEXO_SEGREDO_CODIGOS`), validade de 10 minutos, 5 tentativas, uso único, comparado em tempo constante.
  Um código novo invalida o anterior da mesma finalidade.
- **Finalidades do código:** `CADASTRO`, `RECUPERACAO`, `TROCA_EMAIL`, `EXCLUSAO` (a entrada não pede código,
  decisão D-4). Um código de uma
  finalidade não serve para outra.

### 3.3 Modelo de dados (migração V9)

```sql
CREATE SCHEMA conta;

CREATE TABLE conta.usuario (
    id            bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         text        NOT NULL,
    senha_hash    text        NOT NULL,
    criado_em     timestamptz NOT NULL DEFAULT now(),
    ultima_entrada timestamptz,
    senha_trocada_em timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX usuario_email_idx ON conta.usuario (lower(email));

CREATE TABLE conta.cadastro_pendente (
    email       text        PRIMARY KEY,          -- lower(email)
    senha_hash  text        NOT NULL,
    codigo_hash bytea       NOT NULL,
    tentativas  smallint    NOT NULL DEFAULT 0,
    expira_em   timestamptz NOT NULL
);

CREATE TABLE conta.codigo (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    finalidade  text        NOT NULL CHECK (finalidade IN ('RECUPERACAO','TROCA_EMAIL','EXCLUSAO')),
    codigo_hash bytea       NOT NULL,
    dado        text,                              -- novo e-mail, na troca
    tentativas  smallint    NOT NULL DEFAULT 0,
    expira_em   timestamptz NOT NULL,
    usado_em    timestamptz
);

CREATE TABLE conta.sessao (
    token_hash  bytea       PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    criada_em   timestamptz NOT NULL DEFAULT now(),
    expira_em   timestamptz NOT NULL,
    descricao   text                               -- "Firefox em Linux", derivado do User-Agent na criação
);

CREATE TABLE conta.tentativa_senha (
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE CASCADE,  -- null: e-mail sem conta
    ip_chave    text        NOT NULL,              -- IPv4 ou /64, como EnderecoIp
    em          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE conta.envio_email (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE SET NULL,
    tipo        text        NOT NULL,              -- CODIGO_CADASTRO, CODIGO_RECUPERACAO, ALERTA, RESUMO, AVISO_INATIVIDADE...
    enviado_em  timestamptz NOT NULL DEFAULT now(),
    situacao    text        NOT NULL               -- ENVIADO, RECUSADO_TETO, FALHOU
);
```

`nexopublico_app` recebe `SELECT, INSERT, UPDATE, DELETE` no esquema `conta` (default privileges, como nos demais).

### 3.4 Backend

| Camada | Elementos |
|---|---|
| `core/model` | `Usuario`, `Sessao`, `FinalidadeCodigo` |
| `core/rule` | `CodigoVerificacao` (gerar, comparar em tempo constante), `PoliticaSenha` (tamanho), `EmailNormalizado` |
| `core/port` | `UsuarioPorta`, `CodigoPorta`, `SessaoPorta`, `EnvioEmailPorta`, `SenhaVazadaPorta` |
| `application/usecases/cases/contas` | `IniciarCadastroUsecase`, `ConfirmarCadastroUsecase`, `EntrarUsecase`, `ValidarSessaoUsecase`, `EncerrarSessaoUsecase`, `RecuperarSenhaUsecase`, `TrocarEmailUsecase`, `ExcluirContaUsecase`, `ExportarDadosUsecase`, `LimparContasUsecase` (retenção) |
| `application/service` | `ContasService` (transações; limites de 2.5) |
| `repository/adapter` | `UsuarioAdapter`, `CodigoAdapter`, `SessaoAdapter` (JdbcClient) |
| `infrastructure/email` | `EnvioEmailSmtp` (JavaMailSender), modelos de texto em `resources/email/*.txt` e `.html` |
| `infrastructure/senhas` | `PwnedPasswordsCliente` (k-anonimato, timeout curto; indisponível = aceitar a senha e registrar) |
| `presentation/api` | `ContaInternaApi` em `/interno/conta/*` (credencial INTERNO; nada em `/api`, que segue só leitura) |
| `presentation/agendamento` | `LimpezaContas` (diária: pendentes, códigos, sessões expiradas, retenção) |

Endpoints internos (todos POST, corpo JSON, resposta sem dados que revelem a existência da conta):

```
/interno/conta/cadastro               {email, senha, ip}           → 202
/interno/conta/cadastro/confirmar     {email, codigo, ip, agente}  → {sessao}
/interno/conta/entrada                {email, senha, ip, agente}   → {sessao} | 401 (mensagem única)
/interno/conta/sessoes                {sessao}                     → sessões ativas do usuário
/interno/conta/sessao                 {sessao}                     → {usuario: {id, email}} | 401
/interno/conta/sair                   {sessao, todas}              → 204
/interno/conta/senha/recuperar        {email, ip} → 202 ;  /confirmar {email, codigo, novaSenha} → 204
/interno/conta/email/trocar           {sessao, senha, novoEmail} → 202 ; /confirmar {sessao, codigo} → 204
/interno/conta/excluir                {sessao, senha} → 202 ; /confirmar {sessao, codigo} → 204
/interno/conta/exportar               {sessao}                     → JSON com todos os dados do usuário
```

### 3.5 Frontend

| Rota (página) | Conteúdo |
|---|---|
| `routes/conta/cadastro.tsx` (`/cadastro`) e `cadastro-confirmar.tsx` | formulários |
| `routes/conta/entrar.tsx` (`/entrar`), `recuperar.tsx` | formulários |
| `routes/conta/layout.tsx` (`/conta`) | abas: Resumo, Seguindo (C2), Chave de API (C3), Relatórios salvos (C4), Privacidade e conta |
| `routes/privacidade.tsx` (`/privacidade`) | política de privacidade |

- `lib/sessao.server.ts`: ler e gravar os cookies, validar a sessão com o backend uma vez por requisição
  (middleware raiz), expor o usuário no contexto do loader. Sem cookie: nenhuma chamada extra.
- Cabeçalho: "Entrar" ou o e-mail do usuário com menu (Conta, Sair). O link "Seguir" (C2) aparece nas páginas de
  deputado, proposição e na listagem por tema; sem conta, leva a `/entrar` com retorno à página.
- Campo de código: `inputmode="numeric"`, `autocomplete="one-time-code"`, 6 dígitos; colar funciona.
- Nenhum formulário depende de JavaScript.

### 3.6 Testes e aceite

- Unitários: `CodigoVerificacao` (distribuição, comparação), `PoliticaSenha`, `EmailNormalizado`, casos de uso com
  portas simuladas (código expirado, sexta tentativa, código de outra finalidade, décima primeira senha errada).
- Integração: cadastro de ponta a ponta com um servidor SMTP de teste (GreenMail) capturando o código; respostas
  iguais para e-mail com e sem conta; limites de 2.5; exclusão apaga tudo do esquema `conta`.
- Aceite: na pilha local, cadastro com código, entrada só com senha, encerramento de sessões, troca de e-mail e
  exclusão, com os e-mails capturados; nenhum cookie para quem não entrou (`curl -I` em qualquer página).

---

## 4. C2 — Alertas e resumo por e-mail

### 4.1 O que se pode seguir

| Item | Novidade que gera alerta | Fonte |
|---|---|---|
| Deputado | voto nominal registrado; proposição de autoria apresentada | `core.voto`, `core.autoria` |
| Proposição | tramitação nova; votação da proposição | `core.tramitacao`, `core.votacao_proposicao` |
| Tema de proposição | proposição nova com o tema | `core.proposicao_tema` |
| Votações do Plenário | votação nominal nova | `core.votacao` |

Teto de 50 itens seguidos por conta (e-mails longos demais deixam de ser lidos).

### 4.2 Frequência

- **Diário** (padrão): um e-mail por dia, depois da carga das 05:30, só se houver novidade.
- **Semanal**: um e-mail às segundas, com a semana anterior.
- **Nenhum**: segue os itens só para vê-los em `/conta`.

Nunca mais de um e-mail de alertas por pessoa por dia, para respeitar o teto de 2.4 e a caixa do usuário.

### 4.3 Detecção de novidades

Cada seguimento guarda `visto_ate` (o instante da última novidade incluída num e-mail). O caso de uso
`MontarAlertasUsecase` consulta, por tipo, as linhas com `carga_id` de cargas concluídas depois de `visto_ate`
(a origem por carga já existe no esquema `core`), agrupa por usuário e devolve um resumo por pessoa. Só depois do
envio confirmado `visto_ate` avança: uma falha de envio não perde novidades.

### 4.4 Conteúdo

Assunto: "NexoPúblico: 3 novidades no que você segue (21/10/2026)". Corpo: uma seção por item seguido, com fatos
("Fulano votou Sim em PL 1/2024; orientação do partido: Sim; resultado: aprovada, Plenário, 20/10/2026"), link
para a página e a data da carga. Rodapé: como deixar de seguir, link de descadastro de um clique e a frase "os
dados vêm da Câmara dos Deputados e chegam aqui uma vez por dia".

### 4.5 Modelo de dados (na V9)

```sql
CREATE TABLE conta.seguimento (
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    tipo        text        NOT NULL CHECK (tipo IN ('DEPUTADO','PROPOSICAO','TEMA','PLENARIO')),
    alvo        text        NOT NULL,              -- id da Câmara; '' para PLENARIO
    criado_em   timestamptz NOT NULL DEFAULT now(),
    visto_ate   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (usuario_id, tipo, alvo)
);

ALTER TABLE conta.usuario ADD COLUMN frequencia_alertas text NOT NULL DEFAULT 'DIARIA'
    CHECK (frequencia_alertas IN ('DIARIA','SEMANAL','NENHUMA'));
ALTER TABLE conta.usuario ADD COLUMN token_descadastro bytea;  -- para o link de um clique
```

### 4.6 Backend e frontend

- `application/usecases/cases/alertas`: `SeguirUsecase`, `DeixarDeSeguirUsecase`, `MontarAlertasUsecase`,
  `EnviarAlertasUsecase`; `presentation/agendamento/EnvioAlertas` chamado ao fim de `carregarAno` do ano corrente
  (e às segundas para o semanal).
- `/interno/conta/seguir`, `/deixar-de-seguir`, `/seguimentos`, `/frequencia`; `GET /descadastro?token=…` (link do
  e-mail, sem sessão) e `POST` do mesmo endereço para `List-Unsubscribe-Post`.
- Frontend: botão "Seguir" (formulário POST) nas páginas citadas em 4.1; aba "Seguindo" em `/conta` com a lista, a
  frequência e "parar de seguir".

### 4.7 Testes e aceite

- Integração: uma carga de teste com voto novo de um deputado seguido gera exatamente um e-mail com esse voto;
  falha no SMTP não avança `visto_ate`; teto diário respeitado; descadastro de um clique.

---

## 5. C3 — Chave de API pessoal

- Em `/conta`, "Criar chave": mostra uma vez `nx_` + 32 bytes aleatórios em base64url; guarda prefixo (8
  caracteres, para identificar na lista) e SHA-256. Até 3 chaves ativas por conta; revogar a qualquer momento.
- Uso: cabeçalho `X-Nexo-Chave` em `/api/**`. `LimiteRequisicoesFilter` passa a ter uma terceira origem de chave
  para o balde: a chave (`chave:<id>`), com limite próprio (`NEXO_LIMITE_CHAVE_POR_MINUTO`, padrão 600, rajada
  100). Chave inválida: 401 sem gastar o balde da chave; o IP de origem gasta uma ficha, como na senha interna.
- A validação usa um cache de 1 minuto (hash → id, revogada?), para não consultar o banco a cada requisição.
- A cota de downloads da base (30/h) passa a ser por chave quando ela é enviada.
- Tabela `conta.chave_api (id, usuario_id, prefixo, hash, criada_em, ultimo_uso, revogada_em)`.
- Documentação da API (OpenAPI): esquema de segurança opcional `X-Nexo-Chave`.

---

## 6. C4 — Relatórios com IA usando a chave do próprio usuário

### 6.1 Comportamento

Página `/relatorios` (exige JavaScript):

1. **Chave:** o usuário cola a própria chave da API da Anthropic. Por padrão ela fica só na aba (`sessionStorage`)
   e some ao fechá-la; a opção "lembrar neste navegador" usa `localStorage`, com o aviso de que extensões do
   navegador e qualquer pessoa com acesso ao computador podem lê-la. A chave nunca é enviada ao NexoPúblico.
2. **Dados:** o usuário escolhe um ou mais recortes, com os mesmos filtros do site (seção 6.3). A página mostra o
   que será enviado (tabela resumida e o texto completo, recolhível) e o tamanho em tokens.
3. **Pedido:** campo de texto livre ("Compare os gastos destes deputados em 2025 por categoria e aponte as maiores
   diferenças") e modelos de pedido prontos.
4. **Modelo e custo:** escolha do modelo e do esforço, com a estimativa de custo antes de enviar (6.5).
5. **Resultado:** o texto gerado aparece em tempo real (streaming), com o cabeçalho de identificação (6.7). Pode
   ser copiado, baixado em Markdown, impresso em PDF pelo navegador e, com conta, salvo.

Funciona sem conta: a conta só é necessária para salvar relatórios.

### 6.2 Arquitetura: a chamada sai do navegador

```mermaid
sequenceDiagram
    autonumber
    participant N as Navegador do usuário
    participant S as NexoPúblico (site e API)
    participant A as API da Anthropic

    N->>S: GET /api/... (dados escolhidos, públicos)
    S-->>N: JSON
    N->>N: monta o contexto (6.4) e conta tokens
    N->>A: POST /v1/messages/count_tokens (chave do usuário)
    N->>A: POST /v1/messages, streaming (chave do usuário)
    A-->>N: texto gerado
    N->>S: (opcional, com conta) salvar relatório: pedido, dados, texto, modelo, tokens. Sem a chave.
```

**Por que no navegador:** o servidor não guarda nem vê a chave (nenhum segredo de terceiros para proteger, nenhum
vazamento possível do nosso lado), não paga processamento nem tempo de espera da chamada e não precisa de fila.
A alternativa (o servidor recebe a chave e chama o provedor) exigiria cifrar e guardar segredos de terceiros e
ocuparia o servidor durante cada geração.

**SDK:** `@anthropic-ai/sdk` no bundle do cliente, carregado só na página `/relatorios` (import dinâmico), com
`dangerouslyAllowBrowser: true`. O nome da opção avisa do risco de expor uma chave no navegador; aqui a chave é do
próprio usuário, no navegador dele, que é o caso em que a opção se aplica. O SDK monta os cabeçalhos da chamada;
o código não escreve HTTP à mão.

**CSP por caminho** (Caddy, como em `/incorporar/*`): só `/relatorios` ganha `connect-src 'self'
https://api.anthropic.com`. As demais páginas continuam com `connect-src 'self'`, de modo que um script injetado
em outra página não conseguiria enviar dados para o provedor.

### 6.3 Dados que podem ser enviados

Recortes iniciais, todos de endpoints públicos já existentes:

| Recorte | Endpoint | Conteúdo enviado |
|---|---|---|
| Deputado | `/api/deputados/{id}` e `/gastos` | perfil, métricas com numerador e denominador, medianas, gastos por categoria no ano |
| Comparação de deputados | `/api/deputados/comparar` | métricas e gastos lado a lado |
| Votação | `/api/votacoes/{id}` | placar, orientações, votos por partido |
| Proposição | `/api/proposicoes/{id}` | ementa, autores, temas, tramitação |
| Partido | `/api/partidos/{id}` | bancada, coesão, alinhamento, gastos |
| Gastos (panorama) | `/api/gastos` | totais por mês, categoria, partido e UF |
| Análise | `/api/analises/*` | resultado da análise escolhida |

Sem lançamentos individuais de despesas com documento de fornecedor pessoa física (mesma regra D-4 da
especificação de circulação). Teto de 150 mil tokens de contexto por relatório, para limitar o custo para o
usuário e o tempo de resposta; acima dele, a página pede para reduzir o recorte.

### 6.4 Montagem do contexto

- Os dados vão como texto estruturado (JSON compacto por recorte), cada um dentro de um bloco
  `<dados fonte="/api/deputados/220593?legislatura=57" carga="2026-10-19" sha256="…">`, com a URL, a data da carga
  e o hash dos arquivos de origem (os mesmos de "Como citar"), para que o relatório possa citar a origem.
- O dicionário de cada campo vai junto (definições de `lib/metricas.ts` e dos dicionários da base), para que o
  modelo use as unidades certas.
- Ordem: prompt de sistema (fixo) → dados → pedido do usuário. Sistema e dados levam `cache_control`, para que
  perguntas seguintes sobre os mesmos dados paguem a leitura em cache em vez do preço cheio (o mínimo cacheável
  nos modelos atuais é de 512 tokens).

### 6.5 Modelos, esforço e custo

O usuário escolhe; a página mostra o preço por milhão de tokens e a estimativa antes de enviar. Padrão: Claude Opus
5.5, o modelo padrão recomendado pela Anthropic.

| Modelo | Id | Entrada (US$/M tokens) | Saída (US$/M tokens) | Uso sugerido na página |
|---|---|---|---|---|
| Claude Opus 5.5 | `claude-opus-5-5` | 4,00 | 20,00 | padrão |
| Claude Sonnet 5.5 | `claude-sonnet-5-5` | 2,00 | 10,00 | alternativa mais barata |
| Claude Haiku 5.5 | `claude-haiku-5-5` | 0,10 (até 100 mil tokens) | 0,50 | resumos curtos |

Preços da tabela da Anthropic em 06/10/2026; a página lê a lista de modelos de uma constante revisada a cada
versão e mostra a data dessa revisão.

- **Estimativa:** `client.messages.countTokens({ model, system, messages })` dá os tokens de entrada exatos; a
  saída é estimada pelo `max_tokens` escolhido (o raciocínio do modelo é cobrado como saída). Exemplo: 20 mil
  tokens de dados e 3 mil de resposta custam cerca de US$ 0,14 no Opus 5.5, US$ 0,07 no Sonnet 5.5 e menos de
  US$ 0,01 no Haiku 5.5, mais o raciocínio.
- **Raciocínio adaptativo** (`thinking: { type: "adaptive" }`) e **esforço** (`output_config.effort`): `low`,
  `medium` (padrão do Opus 5.5) ou `high`, com a explicação de que mais esforço custa mais tokens.
- **Saída:** `max_tokens` de 16.000 por padrão, com streaming e `finalMessage()`.

### 6.6 Chamada (referência para a implementação)

Esboço; os nomes devem ser conferidos contra a documentação do SDK na versão instalada:

```ts
import Anthropic from "@anthropic-ai/sdk";

const cliente = new Anthropic({ apiKey: chaveDoUsuario, dangerouslyAllowBrowser: true });

const fluxo = cliente.messages.stream({
  model: modelo, // "claude-opus-5-5" por padrão
  max_tokens: 16000,
  thinking: { type: "adaptive" },
  output_config: { effort },
  system: [{ type: "text", text: SISTEMA_RELATORIO, cache_control: { type: "ephemeral" } }],
  messages: [
    {
      role: "user",
      content: [
        { type: "text", text: dadosMontados, cache_control: { type: "ephemeral" } },
        { type: "text", text: pedidoDoUsuario },
      ],
    },
  ],
});
fluxo.on("text", (trecho) => mostrar(trecho));
const mensagem = await fluxo.finalMessage();
```

- **Recusas:** conferir `stop_reason` antes de ler o conteúdo; `refusal` mostra a mensagem com
  `stop_details.category`; `max_tokens` avisa que a resposta foi cortada. Para Opus 5.5 e Sonnet 5.5, ativar o
  *fallback* do lado do servidor (`fallbacks: "default"` com o beta `server-side-fallback-2026-07-01`, no
  `client.beta.messages`), que refaz uma recusa no modelo adequado; a página diz qual modelo respondeu
  (`mensagem.model`).
- **Erros** pelos tipos do SDK (`AuthenticationError` → "chave inválida"; `RateLimitError` → "limite da sua conta
  na Anthropic"; `APIError` → mensagem com o código), nunca por comparação de texto.
- **Uso:** `mensagem.usage` (entrada, saída, leitura e escrita de cache) aparece no fim do relatório, com o custo
  calculado.

### 6.7 Prompt de sistema e identificação do texto gerado

`SISTEMA_RELATORIO` fica em `app/lib/relatorio/sistema.ts`, versionado (constante `VERSAO_SISTEMA`), em português:

- usar só os dados fornecidos; quando o pedido exigir algo que não está nos dados, dizer o que falta;
- citar a fonte de cada número (o atributo `fonte` do bloco);
- manter unidades, períodos e o significado das métricas conforme o dicionário;
- não avaliar pessoas, partidos ou condutas; descrever o registrado ("valor incomum não indica irregularidade");
- declarar limitações dos dados e do método.

Todo relatório exibido, copiado, baixado ou salvo começa com:

> Texto gerado por modelo de linguagem (`claude-opus-5-5`, esforço `medium`) em 21/10/2026, a pedido do usuário,
> a partir dos dados listados no fim. Não foi revisado pelo NexoPúblico e pode conter erros; confira os números nas
> fontes.

E termina com o apêndice: pedido do usuário, versão do prompt de sistema, recortes enviados (URL, data da carga,
SHA-256) e uso de tokens.

### 6.8 Segurança e privacidade

- **Saída do modelo é texto não confiável:** renderizada como Markdown sanitizado (sem HTML bruto, sem `<img>` com
  origem externa, links só `http(s)` e abertos com `rel="noopener noreferrer"`).
- **Chave:** nunca em URL, log, requisição ao NexoPúblico ou relatório salvo; campo `type="password"` com botão de
  mostrar; botão "apagar a chave deste navegador".
- **Dados:** só dados públicos do site saem para o provedor, sob a conta e os termos da Anthropic aceitos pelo
  próprio usuário; a política de privacidade diz isso.
- **Relatórios salvos** (com conta): `conta.relatorio (id, usuario_id, titulo, pedido, recortes jsonb, modelo,
  versao_sistema, texto, uso jsonb, criado_em)`, teto de 100 por conta e 200 KB por relatório. Privados; nenhum
  link público na primeira versão.

### 6.9 Outros provedores

A pessoa escolhe o provedor e usa a própria chave (`app/lib/relatorio/provedores.ts`). Claude continua pelo SDK da
Anthropic, com preços, contagem exata de tokens e esforço. Os demais (OpenAI, Gemini, Qwen, DeepSeek, Mistral, Grok,
Kimi, Groq, OpenRouter) usam a API compatível com a da OpenAI (`POST /chat/completions` com `stream: true`), por
`fetch`, sem SDK novo; todos respondem ao CORS a partir de qualquer origem (verificado em 27/10/2026 com `OPTIONS`).
Mesmo contexto, mesmo prompt de sistema (como mensagem `system`) e mesma identificação do texto.

- **Modelo:** campo livre, com a lista de `GET /models` da conta como sugestão. Sem tabela de preços: a página diz
  que o custo segue a tabela do provedor; o uso de tokens vem do fluxo quando o provedor informa.
- **Entrada máxima:** sem contagem exata, vale a estimativa por caracteres contra o mesmo `TETO_ENTRADA`.
- **Chave e modelo:** guardados por provedor (`nexo:chave-<id>`, `nexo:modelo-<id>`), como a chave do Claude.
- **Relatório salvo:** `modelo` = `provedor:modelo` (Claude continua só com o id); `esforco` vazio fora do Claude.
- **CSP:** os endereços de `PROVEDORES` entram no `connect-src` de `/relatorios` (Caddyfile). Endereço próprio
  (Ollama, LM Studio) ficou de fora: abriria o `connect-src` e o navegador bloqueia rede local a partir de HTTPS.

### 6.10 Testes e aceite

- Unitários (Vitest): montagem do contexto (blocos, atributos, teto de tokens), cálculo de custo a partir de
  `usage`, cabeçalho e apêndice do relatório, sanitização do Markdown (casos com `<script>`, `javascript:`,
  imagens externas).
- Teste manual com uma chave real, com o usuário autorizando o gasto: um relatório por modelo; conferir o streaming,
  a recusa simulada, a chave inválida e o uso de cache numa segunda pergunta (`cache_read_input_tokens` > 0).
- Aceite: com as ferramentas de rede do navegador, nenhuma requisição ao NexoPúblico contém a chave; `/relatorios`
  é a única página com `api.anthropic.com` no `connect-src`.

---

## 7. C5 — Atração de usuários

Sem custo de infraestrutura; tempo do responsável. Medido pela seção "De onde vêm as visitas" e pelo Search
Console (spec-circulacao F0 e F3).

| Público | Ação | O que oferecer |
|---|---|---|
| Jornalismo de dados | Contato com Abraji, Escola de Dados, editorias de dados | base para download com hash e dicionário; gráficos incorporáveis; feeds |
| Universidades | Professores de ciência política, administração pública, estatística | a base como material de aula; "Como citar" |
| Catálogos de dados | Publicar os conjuntos na Base dos Dados, no Kaggle e no Zenodo (DOI) | citação acadêmica com DOI |
| Buscadores | Search Console, sitemap, prévias | tráfego orgânico |
| Redes | Nota semanal factual ("votações nominais da semana"), com a imagem de prévia | o mesmo conteúdo do resumo semanal (C2) |
| Portfólio | Posts técnicos (ingestão, hash da origem, métricas com numerador e denominador, relatórios com a chave do usuário) | visibilidade técnica |
| Quem tem conta | Resumo semanal (C2) | retorno ao site |

---

## 8. Variáveis novas

| Variável | Onde | Uso |
|---|---|---|
| `NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA` | backend | serviço de e-mail |
| `NEXO_EMAIL_REMETENTE` | backend | ex.: `NexoPúblico <nao-responda@nexopub.gfmachado.dev.br>` |
| `NEXO_EMAIL_TETO_DIARIO` | backend | 2.4 (padrão 250) |
| `NEXO_SEGREDO_CODIGOS` | backend | HMAC dos códigos (32 bytes aleatórios) |
| `NEXO_LIMITE_CHAVE_POR_MINUTO`, `NEXO_LIMITE_CHAVE_RAJADA` | backend | C3 |
| `NEXO_CONTAS` | backend e frontend | liga as funcionalidades de conta (desligado: o site fica como hoje) |

---

## 9. Plano de entrega

Ordem decidida (D-5): contas antes dos relatórios com IA.

| Fase | Entregas | Depende de | Custo novo |
|---|---|---|---|
| **I0 — no ar** | Hetzner CAX11 contratada; Docker; `implantacao/README.md` seções 1 a 10 (build arm64 no servidor); DNS; R2 e `rclone` para o backup; UptimeRobot; Email Routing para `contato@` e `privacidade@` | — | VPS |
| **C1 — conta** | V9 (esquema `conta`), fluxos de 3.1, `/privacidade`, sessão, limites, retenção de 12 meses; Brevo configurado (SPF, DKIM, DMARC) | I0 | 0 (plano gratuito) |
| **C2 — alertas** | seguir, montagem e envio diário/semanal, descadastro | C1 | 0 |
| **C4 — relatórios com IA** | página `/relatorios`, CSP por caminho, relatórios salvos na conta (`conta.relatorio`) | C1 | 0 |
| **C3 — chave de API** | chave, filtro, OpenAPI | C1 | 0 |
| **C5 — atração** | seção 7, contínuo | I0 | 0 |

Cada fase atualiza `arquitetura.md` (esquema `conta`, rotas internas, erros), os READMEs e a página Sobre.

---

## 10. Decisões

Tomadas em 21/10/2026, com prós e contras de cada opção apresentados.

| Id | Decisão | Escolha | Consequência registrada |
|---|---|---|---|
| D-1 | Servidor | Hetzner CAX11 (ARM) | imagens construídas para arm64 (no servidor ou com `buildx`); latência da Europa compensada pelo cache do Cloudflare |
| D-2 | Serviço de e-mail | Brevo, plano gratuito | teto diário no código (2.4); troca por variáveis SMTP se o volume crescer |
| D-3 | Backup fora do servidor | Cloudflare R2 | `rclone` com `crypt`; franquia de 10 GB; DNS e backup no mesmo provedor |
| D-4 | Código de 6 dígitos | só no cadastro (e em recuperação, troca de e-mail e exclusão) | entrada sem segundo fator: limites por conta e por IP, recusa de senhas vazadas e lista de sessões encerráveis (2.5, 3.1) |
| D-5 | Ordem | contas antes dos relatórios com IA | os relatórios já entram com a opção de salvar |
| D-6 | Modelo padrão nos relatórios | Claude Opus 5.5, com Sonnet 5.5 e Haiku 5.5 selecionáveis e o custo visível | — |
| D-7 | Contas inativas | excluídas após 12 meses sem entrada, com aviso 30 dias antes | quem usa o site só em períodos eleitorais pode perder a conta entre um ciclo e outro |

---

## 11. Riscos e limitações

| Risco | Efeito | Mitigação |
|---|---|---|
| Plano gratuito de e-mail esgota | códigos ou alertas não saem | teto no código abaixo do plano (2.4), códigos com prioridade, troca de serviço por variável |
| E-mails no spam | cadastro não conclui | SPF, DKIM, DMARC; texto simples; remetente fixo |
| Abuso do cadastro para enviar e-mails a terceiros | reputação do domínio | limites de 2.5; mesma resposta para todos os casos |
| Senha reutilizada de outro site (entrada sem código, D-4) | acesso à conta de terceiros: seguimentos, relatórios salvos, chave de API | recusa de senhas vazadas no cadastro e na troca; limites por conta e por IP; lista de sessões; a conta não guarda dado sensível além do e-mail |
| Vazamento do banco | e-mails expostos | só hash de senha, códigos e tokens; e-mail é o único dado pessoal; backup cifrado no R2 (`rclone crypt`) |
| Chave de IA lida por extensão do navegador | gasto na conta do usuário | padrão só na aba; aviso explícito; botão para apagar |
| Texto gerado com erro ou viés | leitor tomado por informação falsa | identificação obrigatória, apêndice com dados e pedido, prompt de sistema restritivo |
| Preços dos modelos mudam | estimativa errada | constante com data de revisão; custo final calculado do `usage` real |
| Uma VPS só | indisponibilidade em falha do servidor | backup diário fora do servidor; restauração documentada; monitoramento externo |
