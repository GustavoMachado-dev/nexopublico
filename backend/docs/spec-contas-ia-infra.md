# NexoPúblico — specification: accounts, alerts, AI reports and lowest-cost infrastructure

This document specifies the features that require identifying the user (account, email alerts, personal API
key), the reports generated with a language model using the user's own API key, and the minimum
infrastructure to put NexoPúblico online at the lowest monthly cost. It follows
[`arquitetura.md`](arquitetura.md) (layers, names, endpoint checklist) and the frontend conventions
(`nexopublico-frontend/README.md`). It complements [`spec-circulacao.md`](spec-circulacao.md), whose section 1.2 left
accounts out of scope; this specification revisits that decision and states what changes.

Status: approved on 2026-10-21, with the decisions in section 10. Implemented on 2026-10-22: C1, C2, C3 and C4 (code and
tests; in production after deployment, I0). Differences between the implementation and this specification: alert
news is detected by the internal identifier, not by `carga_id` (4.3; see `arquitetura.md`); the
unsubscribe link uses a recomputed HMAC token, with no `token_descadastro` column (4.5); the reports do not use the
server-side *fallback* (6.6): a refusal is shown as such. Third-party prices are estimates from October 2026
and must be checked before signing up.

---

## 0. Summary

| Id | Feature | Benefit for the user | Monthly cost for the project | Effort |
|---|---|---|---|---|
| I0 | Lowest-cost infrastructure | Site online, with backups off the server | one virtual server (about € 4–6); everything else on free tiers | M |
| C1 | Account: unique email and password; 6-digit code at registration (and for recovery, email change and deletion) | Identity for the features below | zero beyond transactional email (free tier) | L |
| C2 | Email alerts and digest | Learn about new votes, proceedings and proposals for what you follow, without coming back to the site | same | L |
| C3 | Personal API key | Own request limit, independent of the IP | zero | S |
| C4 | AI reports (the user's own key) | Tailored reports from the chosen data | zero: the user pays the provider with their own key | L |
| C5 | Attracting users | — | zero (time) | ongoing |

Effort: **S** up to 1 day; **M** 2 to 4 days; **L** 5 days or more. Estimates.

Decided order (section 9, decision D-5): I0 → C1 → C2 → C4 → C3.

---

## 1. Goal, scope and principles

### 1.1 Goal

Give frequent users of the site a reason to come back (alerts), a way to use the API without hitting the
per-IP limit (personal key) and a way to produce texts from the data with a language model
(AI reports), without increasing the project's fixed cost beyond one server.

### 1.2 Out of scope

- Social login (Google, GitHub): more dependencies and third-party data; it may come later.
- Payment, plans or paid quotas.
- A project AI key (NexoPúblico paying for the model): the cost would grow with usage. Only the user's key.
- AI providers other than Anthropic in the first version (section 6.9).
- Public comments, public profiles or any user content visible to others.

### 1.3 Principles

1. **People without an account lose nothing.** Browsing, citing, downloading, embedding and subscribing to feeds remain
   available without login. The account only adds what requires identifying the person.
2. **Minimal personal data.** Email, password hash and what the person follows. No name, phone number or ID document.
   No browsing data linked to the account.
3. **The user's AI key never reaches the server.** The call to the model leaves from the user's browser
   (section 6.2).
4. **Fixed cost of one server.** Every external service has a free tier sufficient for the initial volume, and every
   free-tier limit has a cap in the code that prevents exceeding it without a decision (section 2.4).
5. **Scientific tone in emails and reports too.** Facts with date and source; no evaluation of people. AI-generated
   text is identified as such, along with the data and the request that produced it.
6. **Works without JavaScript wherever there is no reason otherwise.** Registration, sign-in, alerts and API keys are
   forms. AI reports require JavaScript, because the call leaves from the browser.

---

## 2. Cross-cutting decisions

### 2.1 Lowest-cost infrastructure (I0)

The project has the domain `nexopublico.app.br` on Cloudflare. `implantacao/README.md`
already describes a single server with Docker Compose (Postgres, backend, frontend, Caddy) behind Cloudflare. What
still has to be contracted or configured:

| Need | Recommendation | Alternatives | Estimated cost | Limit that matters |
|---|---|---|---|---|
| **Server** (Postgres, backend, frontend, Caddy, data loads) | **Chosen (D-1, changed on 2026-12-16): Hostear Enterprise KVM H4** (x86, 2 vCPU, 4 GB of RAM, 60 GB NVMe, São Paulo); Hetzner CAX11 was the first choice | Oracle Cloud Always Free (ARM, free, subject to availability and reclamation of idle instances); Contabo; DigitalOcean (more expensive) | R$ 69,90/month | memory: the limits in `compose.yaml` add up to 2 GB; Postgres and the system get the rest |
| **DNS, edge TLS, CDN, protection** | Cloudflare Free (already in place) | — | 0 | cache and rate-limit rules counted against the free plan |
| **Transactional email** (codes, alerts) | **Chosen (D-2): Brevo**, free plan | Resend (free with a lower daily limit); Amazon SES (cheaper at volume, requires an AWS account and leaving the sandbox) | 0 at first | the free plan has a daily sending cap: the code respects a configurable cap below it (2.4) |
| **Receiving email** (contact, privacy) | Cloudflare Email Routing: `contato@` and `privacidade@` forwarded to the personal inbox | — | 0 | only receives and forwards |
| **Off-server backup** | **Chosen (D-3): Cloudflare R2** with `rclone` | Backblaze B2; the VPS provider's own storage | 0 within the free allowance (10 GB) | a `pg_dump -Fc` of the whole database measured at hundreds of MB; 14 copies fit |
| **Uptime monitoring** | UptimeRobot (free) for `/` and `/api/sobre/fonte` | Better Stack; Healthchecks.io for the backup cron | 0 | 5 min interval on the free plan |
| **Code and images** | GitHub; images built on the server itself (`docker compose build`) | GitHub Actions + GHCR | 0 | building on the server uses its memory: do it outside data-load hours |
| **Language model** | The user's key (C4) | — | 0 for the project | — |

**Estimated total: the price of the VPS (about € 4–6 per month) plus the annual domain renewal.**

Disk: the README measures 1.54 GB of database (2.5 GB with WAL) with 9 years loaded, about 2 GB of raw files and
11 MB per year in the downloadable dataset. With Docker images and 14 days of local backups, 40 GB is enough; the README suggests
80 GB for headroom, which only changes the cost if the 40 GB plan does not exist at the chosen provider.

ARM (CAX11, chosen) is cheaper, and all the images used (`eclipse-temurin`, `node:24-alpine`, `postgres:18`,
`caddy:2`) exist for arm64. The build has to be done on the machine itself or with `docker buildx` for arm64.

Configuration needed in Cloudflare's DNS for email: SPF and DKIM records (provided by the sending service)
and DMARC (`p=quarantine` after a period on `p=none`) for the domain used as the sender (e.g.
`nao-responda@nexopublico.app.br`). Without them, the codes end up in spam.

### 2.2 The `conta` data schema

User data lives in its own schema, `conta` (account), separate from `core` (Chamber data), `leitura` (aggregates) and
`controle` (data loads, visits). This makes it possible to:

- grant `nexopublico_app` only the permissions it needs in that schema;
- delete or export everything about a user with queries restricted to one schema;
- back it up separately, if needed (the default `pg_dump` includes all of them).

### 2.3 Session: the site's server mediates

The browser never talks to the API as a signed-in user; it talks to the site's server (the *backend for frontend* pattern),
which keeps the session in a cookie and calls the backend with the `INTERNO` (internal) credential and the user's identifier.

- **Cookie:** `__Host-nexo_sessao`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, no `Domain`. Value: a random
  32-byte token (base64url). Only signed-in users receive this cookie.
- **Server:** stores only the SHA-256 of the token (`conta.sessao`), valid for 30 days, renewed on use and
  revocable (sign out, sign out of all devices, password change).
- **CSRF:** POST forms with `SameSite=Lax` and a check of the `Origin` header (equal to `NEXO_SITE_URL`) in
  every action; without `Origin`, check `Referer`; without either, reject.
- **Cache:** responses to signed-in users are sent with `Cache-Control: private, no-store`. Shared queries
  (`getWithCache`) stay the same, because they do not depend on the user.
- **Site text:** the About page currently says "sem cookies" (no cookies). It will say: "sem cookies para quem não tem conta;
  quem entra recebe um cookie de sessão, usado só para manter a entrada" (no cookies for people without an account;
  those who sign in get a session cookie, used only to keep them signed in).

### 2.4 Transactional email and caps

- **Port** `EmailSendingPort` (`core/port`), implemented in `infrastructure/email` with `spring-boot-starter-mail`
  (already in `pom.xml`) over the chosen service's SMTP. Switching services means changing four variables
  (`NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA`).
- **Global daily cap** (`NEXO_EMAIL_TETO_DIARIO`, default 250, below the free plan), in three shares:
  - codes for existing accounts (recovery, email change, deletion) may use the whole cap;
  - registration codes and notices stop at the cap minus the reserve (`emailReservaCodigos`, 50). Anyone can start
    a registration for any address, so a wave of registrations cannot use up the codes of whoever lost the password
    (security report 20, M2);
  - a code that does not fit makes the form respond 503 with the text "Serviço temporariamente indisponível" and
    `Retry-After`; a notice that does not fit is dropped and logged.

  The log warns once a day when half of the cap is used.
- **Log** of each send in `conta.envio_email` (type, date, status), without the content, for the cap and to
  investigate deliveries.
- **Format:** plain text and minimal HTML; sender `NexoPúblico <nao-responda@…>`; `List-Unsubscribe` and
  `List-Unsubscribe-Post` headers on alerts.

### 2.5 Abuse protection

| Point | Limit | Why |
|---|---|---|
| Code requests (registration, recovery, email change, deletion) per email | 5 per hour, minimum interval of 60 s | prevents using the site to flood third parties' inboxes |
| Code requests per IP (/64 for IPv6) | 20 per hour | same, with different emails |
| Code requests per IPv6 /48 network | 60 per hour, across its /64 prefixes | whoever holds a /48 has 65,536 /64 prefixes |
| New password validations at registration, per IP (and per IPv6 /48) | 20 per hour (60 per /48), before the leaked-password lookup and the hash | each validation costs up to 3 s of waiting for Pwned Passwords plus an Argon2 hash (security report 20, M1) |
| Password attempts per account | 10 per 15 min, then an increasing wait | password guessing; with no code at sign-in (D-4), this limit and the rejection of leaked passwords are the main protection |
| Password attempts per IP | 30 per 15 min, across all accounts | trying the same password on many accounts |
| Code attempts | 5 per code; the code is then invalidated | 6 digits = 1 million combinations |
| Password recovery confirmation | the code is checked before the new password; it is used only after the password is accepted | the leaked-password lookup and the hash run only for whoever holds the code, and a rejected password does not spend it |
| Bots on registration and recovery (optional) | Cloudflare Turnstile, checked by the site's server before calling the backend (`NEXO_TURNSTILE_CHAVE`, `NEXO_TURNSTILE_SEGREDO`) | the limits per IP do not stop someone with many addresses from using up the daily email cap |
| Registrations per IP | 5 per day | mass account creation |
| Responses | identical whether or not the email is registered ("se houver uma conta com este e-mail, enviamos um código": if there is an account with this email, we sent a code) | do not reveal who has an account |

The counters live in memory (Caffeine), like `RequestsPerClient`; those for password and code attempts live
in the database, because they must survive restarts.

### 2.6 LGPD

- **Legal basis:** performance of a contract (the account and what it offers) and consent for alerts (opt-in per
  followed item and for the weekly digest).
- **`/privacidade` page:** what data, what for, for how long, who it is shared with (the email
  service; in AI reports, the data goes from the user's browser to the AI provider, under the
  user's own account), rights and contact (`privacidade@`).
- **Rights on the site itself:** export the data (JSON) and delete the account. Deletion removes the user, sessions,
  follows, keys and saved reports immediately; email sending records are kept without the link to the
  user for 90 days (proof of sending) and then deleted.
- **Retention:** a registration not confirmed within 24 h is deleted; expired codes, within 24 h; expired sessions, within 7
  days; an account with no sign-in for 12 months (decision D-7) receives an email warning and is deleted 30 days later, if there is
  no new sign-in.
- **Controller:** the person responsible for the project (a natural person); the text must say so.

---

## 3. C1 — Account

### 3.1 Flows

**Registration**
1. `/cadastro`: email, password (twice) and acceptance of the privacy policy.
2. The server stores a pending registration (`conta.cadastro_pendente`: normalized email, password hash, code
   hash, expiry) and sends the code. If the email already has an account, it sends an email warning ("alguém tentou criar
   uma conta com este e-mail; se foi você, entre ou recupere a senha": someone tried to create an account with this
   email; if it was you, sign in or recover your password), and the screen shows the same message in both
   cases.
3. `/cadastro/confirmar`: the 6-digit code. Correct within 10 minutes and 5 attempts: creates the user,
   opens the session and redirects to `/conta`.

**Sign-in** (decision D-4: code only at registration)
1. `/entrar`: email and password. Wrong password or nonexistent account: the same message.
2. Correct password: opens the session. No code: the protection is the password policy (3.2), the rejection of leaked passwords and the
   attempt limits per account and per IP (2.5).
3. On the `/conta` page, the list of active sessions (browser, date) allows ending any of them; changing the password
   ends all of them.

**Recover password:** email → code → new password → all sessions ended.

**Change email:** current password + new email → code sent to the new address → change; notice sent to the old one.

**Delete account:** password + code → immediate deletion (2.6).

```mermaid
sequenceDiagram
    autonumber
    participant N as Browser
    participant S as Site server
    participant B as Backend (/interno/conta)
    participant E as Email service

    N->>S: POST /cadastro (email, password)
    S->>B: POST /interno/conta/cadastro (INTERNO credential, IP)
    B->>B: limits, password policy, leaked password?
    B->>E: 6-digit code (or a notice, if the email already has an account)
    S-->>N: /cadastro/confirmar
    N->>S: POST /cadastro/confirmar (code)
    S->>B: POST /interno/conta/cadastro/confirmar
    B-->>S: user created, session (token)
    S-->>N: Set-Cookie __Host-nexo_sessao
    Note over N,B: Subsequent sign-ins: email and password, no code.
```

### 3.2 Rules

- **Unique email:** normalized (no leading/trailing spaces, domain in lowercase; the local part is kept as
  typed, because some providers are case-sensitive) and compared case-insensitively
  (`citext` or a unique index on `lower(email)`).
- **Password:** minimum of 10 characters, maximum of 128, no composition rules (NIST SP 800-63B). Rejected if it
  appears in leaked-password lists (k-anonymity query to Pwned Passwords: only the first 5 characters of the
  SHA-1 leave the server). Hashed with Argon2id (Spring Security's `Argon2PasswordEncoder`; parameters tuned for
  about 100 ms on the VPS).
- **Code:** 6 digits drawn with `SecureRandom` (000000–999999), stored as HMAC-SHA-256 with a server secret
  (`NEXO_SEGREDO_CODIGOS`), valid for 10 minutes, 5 attempts, single use, compared in constant time.
  A new code invalidates the previous one for the same purpose.
- **Code purposes:** `CADASTRO`, `RECUPERACAO`, `TROCA_EMAIL`, `EXCLUSAO` (registration, recovery, email change,
  deletion; sign-in does not require a code, decision D-4). A code for one
  purpose does not work for another.

### 3.3 Data model (migration V9)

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

`nexopublico_app` gets `SELECT, INSERT, UPDATE, DELETE` on the `conta` schema (default privileges, as in the others).

### 3.4 Backend

| Layer | Elements |
|---|---|
| `core/model` | `User`, `UserSession`, `VerificationPurpose` |
| `core/rule` | `VerificationCode` (generate, compare in constant time), `PasswordPolicy` (length), `NormalizedEmail` |
| `core/port` | `UserPort`, `CodePort`, `SessionPort`, `EmailSendingPort`, `LeakedPasswordPort` |
| `application/usecases/cases/accounts` | `StartRegistrationUsecase`, `ConfirmRegistrationUsecase`, `SignInUsecase`, `ValidateSessionUsecase`, `EndSessionUsecase`, `RecoverPasswordUsecase`, `ChangeEmailUsecase`, `DeleteAccountUsecase`, `ExportDataUsecase`, `CleanUpAccountsUsecase` (retention) |
| `application/service` | `AccountsService` (transactions; limits from 2.5) |
| `repository/adapter` | `UserAdapter`, `CodeAdapter`, `SessionAdapter` (JdbcClient) |
| `infrastructure/email` | `SmtpEmailSender` (JavaMailSender), text templates in `resources/email/*.txt` and `.html` |
| `infrastructure/passwords` | `PwnedPasswordsClient` (k-anonymity, short timeout; unavailable = accept the password and log it) |
| `presentation/api` | `InternalAccountApi` at `/interno/conta/*` (`INTERNO` credential; nothing under `/api`, which stays read-only) |
| `presentation/scheduling` | `AccountCleanup` (daily: pending registrations, codes, expired sessions, retention) |

Internal endpoints (all POST, JSON body, responses with no data that reveals whether the account exists):

```
/interno/conta/cadastro               {email, senha, ip}           → 202
/interno/conta/cadastro/confirmar     {email, codigo, ip, agente}  → {sessao}
/interno/conta/entrada                {email, senha, ip, agente}   → {sessao} | 401 (single message)
/interno/conta/sessoes                {sessao}                     → the user's active sessions
/interno/conta/sessao                 {sessao}                     → {usuario: {id, email}} | 401
/interno/conta/sair                   {sessao, todas}              → 204
/interno/conta/senha/recuperar        {email, ip} → 202 ;  /confirmar {email, codigo, novaSenha} → 204
/interno/conta/email/trocar           {sessao, senha, novoEmail} → 202 ; /confirmar {sessao, codigo} → 204
/interno/conta/excluir                {sessao, senha} → 202 ; /confirmar {sessao, codigo} → 204
/interno/conta/exportar               {sessao}                     → JSON with all of the user's data
```

### 3.5 Frontend

| Route (page) | Content |
|---|---|
| `routes/account/sign-up.tsx` (`/cadastro`) and `sign-up-confirm.tsx` | forms |
| `routes/account/sign-in.tsx` (`/entrar`), `recover-password.tsx` | forms |
| `routes/account/layout.tsx` (`/conta`) | tabs: Resumo, Seguindo (C2), Chave de API (C3), Relatórios salvos (C4), Privacidade e conta (Summary, Following, API key, Saved reports, Privacy and account) |
| `routes/privacy.tsx` (`/privacidade`) | privacy policy |

- `lib/session.server.ts`: read and write the cookies, validate the session with the backend once per request
  (root middleware), expose the user in the loader context. Without a cookie: no extra call.
- Header: "Entrar" (sign in) or the user's email with a menu (Conta, Sair: account, sign out). The "Seguir" (follow) link (C2) appears on the
  deputy and proposal pages and on the listing by topic; without an account, it leads to `/entrar` and returns to the page afterwards.
- Code field: `inputmode="numeric"`, `autocomplete="one-time-code"`, 6 digits; pasting works.
- No form depends on JavaScript.

### 3.6 Tests and acceptance

- Unit: `VerificationCode` (distribution, comparison), `PasswordPolicy`, `NormalizedEmail`, use cases with
  mocked ports (expired code, sixth attempt, code for another purpose, eleventh wrong password).
- Integration: end-to-end registration with a test SMTP server (GreenMail) capturing the code; identical
  responses for emails with and without an account; limits from 2.5; deletion removes everything from the `conta` schema.
- Acceptance: on the local stack, registration with a code, sign-in with only the password, ending sessions, email change and
  deletion, with the emails captured; no cookie for anyone who has not signed in (`curl -I` on any page).

---

## 4. C2 — Email alerts and digest

> **Changed on 2026-11-29.** Following stays, but there are no alert e-mails: the news of each followed item
> shows up on the site, on the following page (last 30 days). The frequency and the unsubscribe link were removed;
> migration V17 drops `frequencia_alertas` and `alertas_verificados_em`. The rest of this chapter is the original
> design, kept as a record.

### 4.1 What can be followed

| Item | News that triggers an alert | Source |
|---|---|---|
| Deputy | roll-call vote recorded; authored proposal introduced | `core.voto`, `core.autoria` |
| Legislative proposal | new proceeding; voting event on the proposal | `core.tramitacao`, `core.votacao_proposicao` |
| Proposal topic | new proposal with the topic | `core.proposicao_tema` |
| Plenary voting events | new roll-call voting event | `core.votacao` |

Cap of 50 followed items per account (emails that are too long stop being read).

### 4.2 Frequency

- **Daily** (default): one email per day, after the 05:30 data load, only if there is news.
- **Weekly**: one email on Mondays, covering the previous week.
- **None**: follows the items only to see them on `/conta`.

Never more than one alert email per person per day, to respect the cap from 2.4 and the user's inbox.

### 4.3 Detecting news

Each follow stores `visto_ate` (the instant of the last news item included in an email). The
`BuildAlertsUsecase` use case queries, per type, the rows whose `carga_id` belongs to data loads completed after `visto_ate`
(per-load lineage already exists in the `core` schema), groups them by user and returns one summary per person. Only after
sending is confirmed does `visto_ate` advance: a sending failure does not lose news.

### 4.4 Content

Subject: "NexoPúblico: 3 novidades no que você segue (21/10/2026)" (3 news items in what you follow). Body: one section per followed item, with facts
("Fulano votou Sim em PL 1/2024; orientação do partido: Sim; resultado: aprovada, Plenário, 20/10/2026"), a link
to the page and the data-load date. Footer: how to stop following, a one-click unsubscribe link and the sentence "os
dados vêm da Câmara dos Deputados e chegam aqui uma vez por dia" (the data comes from the Chamber of Deputies and arrives here once a day).

### 4.5 Data model (in V9)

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

### 4.6 Backend and frontend

- `application/usecases/cases/alerts`: `FollowUsecase`, `UnfollowUsecase`, `BuildAlertsUsecase`,
  `SendAlertsUsecase`; `presentation/scheduling/AlertSending` called at the end of `loadYear` for the current year
  (and on Mondays for the weekly digest).
- `/interno/conta/seguir`, `/deixar-de-seguir`, `/seguimentos`, `/frequencia`; `GET /descadastro?token=…` (link in the
  email, no session) and a `POST` to the same address for `List-Unsubscribe-Post`.
- Frontend: "Seguir" (follow) button (POST form) on the pages listed in 4.1; "Seguindo" (following) tab on `/conta` with the list, the
  frequency and "parar de seguir" (stop following).

### 4.7 Tests and acceptance

- Integration: a test data load with a new vote by a followed deputy generates exactly one email with that vote;
  an SMTP failure does not advance `visto_ate`; daily cap respected; one-click unsubscribe.

---

## 5. C3 — Personal API key

- On `/conta`, "Criar chave" (create key): shows `nx_` + 32 random bytes in base64url once; stores the prefix (8
  characters, to identify it in the list) and the SHA-256. Up to 3 active keys per account; revocable at any time.
- Usage: `X-Nexo-Chave` header on `/api/**`. `RateLimitFilter` gets a third key source
  for the bucket: the API key (`chave:<id>`), with its own limit (`NEXO_LIMITE_CHAVE_POR_MINUTO`, default 600, burst
  100). Invalid key: 401 without spending the key's bucket; the originating IP spends one token, as with the internal password.
- Validation uses a 1-minute cache (hash → id, revoked?), so the database is not queried on every request.
- The dataset download quota (15/h) becomes per key when one is sent.
- Table `conta.chave_api (id, usuario_id, prefixo, hash, criada_em, ultimo_uso, revogada_em)`.
- API documentation (OpenAPI): optional `X-Nexo-Chave` security scheme.

---

## 6. C4 — AI reports using the user's own key

> **Removed on 2026-11-29.** The project has no AI: the feature was taken out of the backend, the frontend and the
> Caddyfile, and migration V16 drops `conta.relatorio`. This chapter stays as a record of the decision.

### 6.1 Behavior

The `/relatorios` page (requires JavaScript):

1. **Key:** the user pastes their own Anthropic API key. By default it stays only in the tab (`sessionStorage`)
   and disappears when the tab is closed; the "lembrar neste navegador" (remember in this browser) option uses `localStorage`, with a warning that
   browser extensions and anyone with access to the computer can read it. The key is never sent to NexoPúblico.
2. **Data:** the user picks one or more data slices, with the same filters as the site (section 6.3). The page shows
   what will be sent (a summary table and the full text, collapsible) and its size in tokens.
3. **Request:** a free-text field ("Compare os gastos destes deputados em 2025 por categoria e aponte as maiores
   diferenças": compare these deputies' spending in 2025 by category and point out the largest differences) and ready-made request templates.
4. **Model and cost:** choice of model and effort, with a cost estimate before sending (6.5).
5. **Result:** the generated text appears in real time (streaming), with the identification header (6.7). It can
   be copied, downloaded as Markdown, printed to PDF by the browser and, with an account, saved.

Works without an account: an account is only needed to save reports.

### 6.2 Architecture: the call leaves from the browser

```mermaid
sequenceDiagram
    autonumber
    participant N as User's browser
    participant S as NexoPúblico (site and API)
    participant A as Anthropic API

    N->>S: GET /api/... (chosen data, public)
    S-->>N: JSON
    N->>N: builds the context (6.4) and counts tokens
    N->>A: POST /v1/messages/count_tokens (user's key)
    N->>A: POST /v1/messages, streaming (user's key)
    A-->>N: generated text
    N->>S: (optional, with an account) save report: request, data, text, model, tokens. Without the key.
```

**Why in the browser:** the server neither stores nor sees the key (no third-party secret to protect, no possible
leak on our side), does not pay for processing or for the call's waiting time, and needs no queue.
The alternative (the server receives the key and calls the provider) would require encrypting and storing third-party secrets and
would tie up the server during each generation.

**SDK:** `@anthropic-ai/sdk` in the client bundle, loaded only on the `/relatorios` page (dynamic import), with
`dangerouslyAllowBrowser: true`. The option's name warns about the risk of exposing a key in the browser; here the key belongs to the
user, in their own browser, which is exactly the case the option is meant for. The SDK builds the call's headers;
the code does not write HTTP by hand.

**Per-path CSP** (Caddy, as for `/incorporar/*`): only `/relatorios` gets `connect-src 'self'
https://api.anthropic.com`. All other pages keep `connect-src 'self'`, so that a script injected
into another page could not send data to the provider.

### 6.3 Data that can be sent

Initial data slices, all from existing public endpoints:

| Slice | Endpoint | Content sent |
|---|---|---|
| Deputy | `/api/deputados/{id}` and `/gastos` | profile, metrics with numerator and denominator, medians, spending by category in the year |
| Deputy comparison | `/api/deputados/comparar` | metrics and spending side by side |
| Voting event | `/api/votacoes/{id}` | tally, guidance, votes by party |
| Legislative proposal | `/api/proposicoes/{id}` | summary (`ementa`), authors, topics, proceedings |
| Party | `/api/partidos/{id}` | caucus, cohesion, alignment, spending |
| Spending (overview) | `/api/gastos` | totals by month, category, party and state |
| Analysis | `/api/analises/*` | result of the chosen analysis |

No individual expense entries with a supplier document belonging to a natural person (same rule D-4 as in the circulation
specification). Cap of 150 thousand context tokens per report, to limit the cost for the
user and the response time; above it, the page asks to narrow the selection.

### 6.4 Building the context

- The data goes as structured text (compact JSON per slice), each inside a block
  `<dados fonte="/api/deputados/220593?legislatura=57" carga="2026-10-19" sha256="…">`, with the URL, the data-load date
  and the hash of the source files (the same as in "Como citar"), so that the report can cite the origin.
- The dictionary for each field goes along (definitions from `lib/metrics.ts` and from the dataset dictionaries), so that the
  model uses the right units.
- Order: system prompt (fixed) → data → user request. System and data carry `cache_control`, so that
  follow-up questions about the same data pay the cache-read price instead of the full price (the minimum cacheable
  size in current models is 512 tokens).

### 6.5 Models, effort and cost

The user chooses; the page shows the price per million tokens and the estimate before sending. Default: Claude Opus
5.5, the default model recommended by Anthropic.

| Model | Id | Input (US$/M tokens) | Output (US$/M tokens) | Suggested use on the page |
|---|---|---|---|---|
| Claude Opus 5.5 | `claude-opus-5-5` | 4.00 | 20.00 | default |
| Claude Sonnet 5.5 | `claude-sonnet-5-5` | 2.00 | 10.00 | cheaper alternative |
| Claude Haiku 5.5 | `claude-haiku-5-5` | 0.10 (up to 100 thousand tokens) | 0.50 | short summaries |

Prices from Anthropic's price table on 2026-10-06; the page reads the list of models from a constant reviewed in each
release and shows the date of that review.

- **Estimate:** `client.messages.countTokens({ model, system, messages })` gives the exact input tokens; the
  output is estimated from the chosen `max_tokens` (the model's reasoning is billed as output). Example: 20 thousand
  tokens of data and 3 thousand of response cost about US$ 0.14 on Opus 5.5, US$ 0.07 on Sonnet 5.5 and less than
  US$ 0.01 on Haiku 5.5, plus reasoning.
- **Adaptive reasoning** (`thinking: { type: "adaptive" }`) and **effort** (`output_config.effort`): `low`,
  `medium` (Opus 5.5's default) or `high`, with the explanation that more effort costs more tokens.
- **Output:** `max_tokens` of 16,000 by default, with streaming and `finalMessage()`.

### 6.6 Call (reference for the implementation)

Sketch; the names must be checked against the SDK documentation for the installed version:

```ts
import Anthropic from "@anthropic-ai/sdk";

const client = new Anthropic({ apiKey: userKey, dangerouslyAllowBrowser: true });

const stream = client.messages.stream({
  model: model, // "claude-opus-5-5" by default
  max_tokens: 16000,
  thinking: { type: "adaptive" },
  output_config: { effort },
  system: [{ type: "text", text: REPORT_SYSTEM, cache_control: { type: "ephemeral" } }],
  messages: [
    {
      role: "user",
      content: [
        { type: "text", text: assembledData, cache_control: { type: "ephemeral" } },
        { type: "text", text: userRequest },
      ],
    },
  ],
});
stream.on("text", (chunk) => show(chunk));
const message = await stream.finalMessage();
```

- **Refusals:** check `stop_reason` before reading the content; `refusal` shows the message with
  `stop_details.category`; `max_tokens` warns that the response was cut off. For Opus 5.5 and Sonnet 5.5, enable the
  server-side *fallback* (`fallbacks: "default"` with the `server-side-fallback-2026-07-01` beta, on
  `client.beta.messages`), which retries a refusal on the appropriate model; the page states which model responded
  (`message.model`).
- **Errors** through the SDK's types (`AuthenticationError` → "chave inválida" (invalid key); `RateLimitError` → "limite da sua conta
  na Anthropic" (your Anthropic account's limit); `APIError` → message with the code), never by comparing text.
- **Usage:** `message.usage` (input, output, cache read and cache write) appears at the end of the report, with the
  calculated cost.

### 6.7 System prompt and identification of the generated text

`REPORT_SYSTEM` lives in `app/lib/report/system.ts`, versioned (constant `SYSTEM_VERSION`), in Portuguese:

- use only the data provided; when the request requires something that is not in the data, say what is missing;
- cite the source of each number (the block's `fonte` attribute);
- keep units, periods and the meaning of the metrics as defined in the dictionary;
- do not evaluate people, parties or conduct; describe what is recorded ("valor incomum não indica irregularidade":
  an unusual amount does not indicate irregularity);
- state the limitations of the data and of the method.

Every report displayed, copied, downloaded or saved starts with:

> Texto gerado por modelo de linguagem (`claude-opus-5-5`, esforço `medium`) em 21/10/2026, a pedido do usuário,
> a partir dos dados listados no fim. Não foi revisado pelo NexoPúblico e pode conter erros; confira os números nas
> fontes.

(Text generated by a language model, at the user's request, from the data listed at the end; not reviewed by
NexoPúblico and may contain errors; check the numbers against the sources.)

And ends with the appendix: the user's request, the system prompt version, the slices sent (URL, data-load date,
SHA-256) and token usage.

### 6.8 Security and privacy

- **Model output is untrusted text:** rendered as sanitized Markdown (no raw HTML, no `<img>` from an
  external origin, only `http(s)` links, opened with `rel="noopener noreferrer"`).
- **Key:** never in a URL, log, request to NexoPúblico or saved report; `type="password"` field with a
  show button; an "apagar a chave deste navegador" (delete the key from this browser) button.
- **Data:** only the site's public data goes to the provider, under the user's own account and the Anthropic terms the
  user accepted; the privacy policy says so.
- **Saved reports** (with an account): `conta.relatorio (id, usuario_id, titulo, pedido, recortes jsonb, modelo,
  versao_sistema, texto, uso jsonb, criado_em)`, cap of 100 per account and 200 KB per report. Private; no
  public link in the first version.

### 6.9 Other providers

The person chooses the provider and uses their own key (`app/lib/report/providers.ts`). Claude still goes through the
Anthropic SDK, with prices, exact token counting and effort. The others (OpenAI, Gemini, Qwen, DeepSeek, Mistral, Grok,
Kimi, Groq, OpenRouter) use the OpenAI-compatible API (`POST /chat/completions` with `stream: true`), via
`fetch`, with no new SDK; all of them answer CORS from any origin (verified on 2026-10-27 with `OPTIONS`).
Same context, same system prompt (as a `system` message) and same identification of the text.

- **Model:** free-text field, with the account's `GET /models` list as suggestions. No price table: the page says
  that the cost follows the provider's price table; token usage comes from the stream when the provider reports it.
- **Maximum input:** without exact counting, a character-based estimate is checked against the same `INPUT_CAP`.
- **Key and model:** stored per provider (`nexo:chave-<id>`, `nexo:modelo-<id>`), like the Claude key.
- **Saved report:** `modelo` = `provedor:modelo` (Claude keeps just the id); `esforco` empty outside Claude.
- **CSP:** the addresses in `PROVIDERS` go into the `connect-src` of `/relatorios` (Caddyfile). Self-hosted endpoints
  (Ollama, LM Studio) were left out: they would open up `connect-src`, and the browser blocks local-network requests from HTTPS.

### 6.10 Tests and acceptance

- Unit (Vitest): context building (blocks, attributes, token cap), cost calculation from
  `usage`, report header and appendix, Markdown sanitization (cases with `<script>`, `javascript:`,
  external images).
- Manual test with a real key, with the user authorizing the spend: one report per model; check the streaming,
  the simulated refusal, the invalid key and cache usage on a second question (`cache_read_input_tokens` > 0).
- Acceptance: with the browser's network tools, no request to NexoPúblico contains the key; `/relatorios`
  is the only page with `api.anthropic.com` in `connect-src`.

---

## 7. C5 — Attracting users

No infrastructure cost; the maintainer's time. Measured by the "De onde vêm as visitas" (where visits come from) section and by Search
Console (spec-circulacao F0 and F3).

| Audience | Action | What to offer |
|---|---|---|
| Data journalism | Contact Abraji, Escola de Dados, data desks | downloadable dataset with hash and dictionary; embeddable charts; feeds |
| Universities | Political science, public administration and statistics professors | the dataset as teaching material; "Como citar" |
| Data catalogs | Publish the datasets on Base dos Dados, Kaggle and Zenodo (DOI) | academic citation with a DOI |
| Search engines | Search Console, sitemap, previews | organic traffic |
| Social networks | A factual weekly note ("votações nominais da semana": the week's roll-call votes), with the preview image | the same content as the weekly digest (C2) |
| Portfolio | Technical posts (ingestion, source hash, metrics with numerator and denominator, reports with the user's key) | technical visibility |
| Account holders | Weekly digest (C2) | return visits to the site |

---

## 8. New variables

| Variable | Where | Use |
|---|---|---|
| `NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA` | backend | email service |
| `NEXO_EMAIL_REMETENTE` | backend | e.g. `NexoPúblico <nao-responda@nexopublico.app.br>` |
| `NEXO_EMAIL_TETO_DIARIO` | backend | 2.4 (default 250) |
| `NEXO_SEGREDO_CODIGOS` | backend | HMAC of the codes (32 random bytes) |
| `NEXO_LIMITE_CHAVE_POR_MINUTO`, `NEXO_LIMITE_CHAVE_RAJADA` | backend | C3 |
| `NEXO_CONTAS` | backend and frontend | turns on the account features (off: the site stays as it is today) |

---

## 9. Delivery plan

Decided order (D-5): accounts before AI reports.

| Phase | Deliverables | Depends on | New cost |
|---|---|---|---|
| **I0 — online** | Hetzner CAX11 contracted; Docker; `implantacao/README.md` sections 1 to 10 (arm64 build on the server); DNS; R2 and `rclone` for backups; UptimeRobot; Email Routing for `contato@` and `privacidade@` | — | VPS |
| **C1 — account** | V9 (`conta` schema), flows from 3.1, `/privacidade`, session, limits, 12-month retention; Brevo configured (SPF, DKIM, DMARC) | I0 | 0 (free plan) |
| **C2 — alerts** | following, daily/weekly building and sending, unsubscribe | C1 | 0 |
| **C4 — AI reports** | `/relatorios` page, per-path CSP, reports saved in the account (`conta.relatorio`) | C1 | 0 |
| **C3 — API key** | key, filter, OpenAPI | C1 | 0 |
| **C5 — attraction** | section 7, ongoing | I0 | 0 |

Each phase updates `arquitetura.md` (`conta` schema, internal routes, errors), the READMEs and the About page.

---

## 10. Decisions

Made on 2026-10-21, with the pros and cons of each option presented.

| Id | Decision | Choice | Recorded consequence |
|---|---|---|---|
| D-1 | Server | Hostear Enterprise KVM H4 (x86, São Paulo), since 2026-12-16; Hetzner CAX11 (ARM) before | Brazilian provider with monthly billing in BRL; Hetzner's sign-up asked for a document and prepaid credit, and Oracle Always Free requires a CNPJ in Brazil |
| D-2 | Email service | Brevo, free plan | daily cap in the code (2.4); switch via SMTP variables if the volume grows |
| D-3 | Off-server backup | Cloudflare R2 | `rclone` with `crypt`; 10 GB free allowance; DNS and backup with the same provider |
| D-4 | 6-digit code | only at registration (and for recovery, email change and deletion) | sign-in without a second factor: limits per account and per IP, rejection of leaked passwords and a list of sessions that can be ended (2.5, 3.1) |
| D-5 | Order | accounts before AI reports | reports ship with the option to save them from the start |
| D-6 | Default model for reports | Claude Opus 5.5, with Sonnet 5.5 and Haiku 5.5 selectable and the cost visible | — |
| D-7 | Inactive accounts | deleted after 12 months without sign-in, with a warning 30 days before | people who only use the site during election periods may lose their account between cycles |

---

## 11. Risks and limitations

| Risk | Effect | Mitigation |
|---|---|---|
| Free email plan runs out | codes or alerts are not sent | cap in the code below the plan (2.4), codes have priority, service switch via variables |
| Emails land in spam | registration cannot be completed | SPF, DKIM, DMARC; plain text; fixed sender |
| Registration abused to send emails to third parties | domain reputation | limits from 2.5; the same response in every case |
| Password reused from another site (sign-in without a code, D-4) | access to someone else's account: follows, saved reports, API key | rejection of leaked passwords at registration and on change; limits per account and per IP; session list; the account holds no sensitive data beyond the email |
| Database leak | emails exposed | only hashes of passwords, codes and tokens; email is the only personal data; encrypted backup on R2 (`rclone crypt`) |
| AI key read by a browser extension | spending on the user's account | tab-only by default; explicit warning; button to delete it |
| Generated text with errors or bias | reader misled by false information | mandatory identification, appendix with data and request, restrictive system prompt |
| Model prices change | wrong estimate | constant with a review date; final cost calculated from the real `usage` |
| A single VPS | unavailability if the server fails | daily off-server backup; documented restore; external monitoring |
