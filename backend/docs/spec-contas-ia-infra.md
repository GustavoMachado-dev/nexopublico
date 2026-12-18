# NexoPúblico — specification: accounts, followed items, API keys and infrastructure

This document specifies the features that require identifying the user (account, followed items, personal API
key) and the infrastructure that runs NexoPúblico. It follows [`arquitetura.md`](arquitetura.md) (layers, names,
endpoint checklist) and the frontend conventions ([`frontend/README.md`](../../frontend/README.md)). It complements
[`spec-circulacao.md`](spec-circulacao.md), whose section 1.2 left accounts out of scope; this specification revisits
that decision and states what changes.

Status: implemented (C1, C2 and C3). The account features are off unless `NEXO_CONTAS=true` (section 7); without
them, the site works as before.

---

## 0. Summary

| Id | Feature | Benefit for the user |
|---|---|---|
| I0 | Infrastructure | Site online on a single server, with backups off the server |
| C1 | Account: unique email and password; 6-digit code at registration (and for recovery, email change and deletion) | Identity for the features below |
| C2 | Followed items | The news of followed deputies, proposals, topics and Plenary voting events, gathered on one page of the site |
| C3 | Personal API key | Own request limit, independent of the IP |
| C4 | AI reports | Removed (section 6) |

---

## 1. Goal, scope and principles

### 1.1 Goal

Give frequent users of the site a reason to come back (followed items and their news) and a way to use the API
without hitting the per-IP limit (personal key), without adding servers.

### 1.2 Out of scope

- Social login (Google, GitHub): more dependencies and third-party data.
- Payment, plans or paid quotas.
- Alert emails: the news of followed items is shown on the site (section 4).
- Features based on language models (section 6).
- Public comments, public profiles or any user content visible to others.

### 1.3 Principles

1. **People without an account lose nothing.** Browsing, citing, downloading, embedding and subscribing to feeds remain
   available without login. The account only adds what requires identifying the person.
2. **Minimal personal data.** Email, password hash, what the person follows and a short profile (name, date of birth,
   state, usage profile) used only for aggregate audience statistics, published in groups of 5 accounts or more
   ([`conformidade-legal.md`](conformidade-legal.md)). No phone number or ID document. No browsing data linked to the
   account.
3. **One server.** External services are limited to DNS and edge (Cloudflare), transactional email and off-server
   storage for backups, and every external quota has a cap in the code that prevents exceeding it without a decision
   (section 2.4).
4. **Scientific tone in emails too.** Facts with date and source; no evaluation of people.
5. **Works without JavaScript.** Registration, sign-in, following and API keys are forms.

---

## 2. Cross-cutting decisions

### 2.1 Infrastructure (I0)

A single server with Docker Compose (Postgres, backend, frontend, Caddy) behind Cloudflare, on the domain
`nexopublico.app.br`. [`implantacao/README.md`](../implantacao/README.md) has the steps; `compose.yaml`, `Caddyfile`
and `.env.exemplo` explain each choice in their comments.

| Need | Choice | Limit that matters |
|---|---|---|
| **Server** (Postgres, backend, frontend, Caddy, data loads) | One x86 KVM VPS (D-1) | memory: every container has a `mem_limit` in `implantacao/compose.yaml`; the comments there explain the split |
| **DNS, edge TLS, CDN, protection** | Cloudflare | cache and rate-limit rules |
| **Transactional email** (codes, notices) | Brevo over SMTP (D-2) | the service has a daily sending cap: the code respects a configurable cap below it (2.4) |
| **Receiving email** (contact, privacy) | Cloudflare Email Routing: `contato@` and `privacidade@` forwarded to the maintainer's inbox | only receives and forwards |
| **Off-server backup** | Cloudflare R2 with `rclone crypt` (D-3) | a `pg_dump -Fc` of the whole database measured at hundreds of MB; 14 copies are kept |
| **Uptime monitoring** | External HTTP check of `/` and `/api/sobre/fonte` | — |
| **Images** | Built on the server itself (`docker compose build`) | building uses the server's memory: do it outside data-load hours |

Disk: with the years 2008 to 2026 loaded, about 16 GB are used (database, Chamber files and Docker images).

Email DNS records in Cloudflare: SPF and DKIM (provided by the sending service) and DMARC (`p=quarantine` after a
period on `p=none`) for the domain used as the sender (e.g. `nao-responda@nexopublico.app.br`). Without them, the
codes end up in spam.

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
- **Site text:** visit counting stays cookie-free; the privacy policy states that only people who sign in receive a
  cookie, the session cookie, used only to keep them signed in.

### 2.4 Transactional email and caps

- **Port** `EmailSendingPort` (`core/port/account`), implemented by `SmtpEmailSender` (`infrastructure/account`) with
  `spring-boot-starter-mail` over the email service's SMTP. Switching services means changing four variables
  (`NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA`).
- **Global daily cap** (`NEXO_EMAIL_TETO_DIARIO`, default 250, below the service's daily quota), in three shares:
  - codes for existing accounts (recovery, email change, deletion) may use the whole cap;
  - registration codes and notices stop at the cap minus the reserve (`emailReservaCodigos`, 50). Anyone can start
    a registration for any address, so a wave of registrations cannot use up the codes of whoever lost the password;
  - a code that does not fit makes the form respond 503 with the text "Serviço temporariamente indisponível" and
    `Retry-After`; a notice that does not fit is dropped and logged.

  The log warns once a day when half of the cap is used.
- **Log** of each send in `conta.envio_email` (type, date, status), without the content, for the cap and to
  investigate deliveries.
- **Format:** plain text and minimal HTML; sender `NexoPúblico <nao-responda@…>`.

### 2.5 Abuse protection

| Point | Limit | Why |
|---|---|---|
| Code requests (registration, recovery, email change, deletion) per email | 5 per hour, minimum interval of 60 s | prevents using the site to flood third parties' inboxes |
| Code requests per IP (/64 for IPv6) | 20 per hour | same, with different emails |
| Code requests per IPv6 /48 network | 60 per hour, across its /64 prefixes | whoever holds a /48 has 65,536 /64 prefixes |
| New password validations at registration, per IP (and per IPv6 /48) | 20 per hour (60 per /48), before the leaked-password lookup and the hash | each validation costs up to 3 s of waiting for Pwned Passwords plus an Argon2 hash |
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

- **Legal basis and policy text:** [`conformidade-legal.md`](conformidade-legal.md) records the legal basis of each
  processing and maps every statement of the Terms of Use and the Privacy Policy to the code.
- **`/privacidade` page:** what data, what for, for how long, who it is shared with (hosting, email service,
  Cloudflare), rights and contact (`privacidade@`).
- **Rights on the site itself:** export the data (JSON) and delete the account. Deletion removes the user, sessions,
  follows and keys immediately; email sending records are kept without the link to the user for 90 days (proof of
  sending) and then deleted.
- **Retention:** a registration not confirmed within 24 h is deleted; expired codes, within 24 h; expired sessions, within 7
  days; IPs of password attempts, after 1 day; an account with no sign-in for 12 months (decision D-7) receives an email
  warning and is deleted 30 days later, if there is no new sign-in.
- **Controller:** the person responsible for the project (a natural person); the text says so.

---

## 3. C1 — Account

### 3.1 Flows

**Registration**
1. `/cadastro`: profile (name, date of birth, state, usage profile), email, password (twice) and acceptance of the
   Terms of Use and the Privacy Policy.
2. The server stores a pending registration (`conta.cadastro_pendente`: normalized email, password hash, code
   hash, profile, accepted version, expiry) and sends the code. If the email already has an account, it sends an email
   warning ("alguém tentou criar uma conta com este e-mail; se foi você, entre ou recupere a senha": someone tried to
   create an account with this email; if it was you, sign in or recover your password), and the screen shows the same
   message in both cases.
3. Second step on the same page: the 6-digit code. Correct within 10 minutes and 5 attempts: creates the user,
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

**New terms:** an account without a profile, or without acceptance of the current version of the Terms and the Policy,
is taken to `/conta/perfil` and continues only after saving it.

```mermaid
sequenceDiagram
    autonumber
    participant N as Browser
    participant S as Site server
    participant B as Backend (/interno/conta)
    participant E as Email service

    N->>S: POST /cadastro (profile, email, password)
    S->>B: POST /interno/conta/cadastro (INTERNO credential, IP)
    B->>B: limits, password policy, leaked password?
    B->>E: 6-digit code (or a notice, if the email already has an account)
    S-->>N: code step
    N->>S: POST /cadastro (code)
    S->>B: POST /interno/conta/cadastro/confirmar
    B-->>S: user created, session (token)
    S-->>N: Set-Cookie __Host-nexo_sessao
    Note over N,B: Subsequent sign-ins: email and password, no code.
```

### 3.2 Rules

- **Unique email:** normalized (no leading/trailing spaces, domain in lowercase; the local part is kept as
  typed, because some providers are case-sensitive) and compared case-insensitively
  (unique index on `lower(email)`).
- **Password:** minimum of 10 characters, maximum of 128, no composition rules (NIST SP 800-63B). Rejected if it
  appears in leaked-password lists (k-anonymity query to Pwned Passwords: only the first 5 characters of the
  SHA-1 leave the server). Hashed with Argon2id (`Argon2PasswordHash`; parameters tuned for about 100 ms on the
  server).
- **Code:** 6 digits drawn with `SecureRandom` (000000–999999), stored as HMAC-SHA-256 with a server secret
  (`NEXO_SEGREDO_CODIGOS`), valid for 10 minutes, 5 attempts, single use, compared in constant time.
  A new code invalidates the previous one for the same purpose.
- **Code purposes:** `CADASTRO`, `RECUPERACAO`, `TROCA_EMAIL`, `EXCLUSAO` (registration, recovery, email change,
  deletion; sign-in does not require a code, decision D-4). A code for one
  purpose does not work for another.
- **Minimum age:** 18 years (`ProfilePolicy`; the reason is in `conformidade-legal.md`).

### 3.3 Data model (migrations V9, V10 and V11)

```sql
CREATE SCHEMA conta;

CREATE TABLE conta.usuario (
    id                   bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email                text        NOT NULL,
    senha_hash           text        NOT NULL,
    criado_em            timestamptz NOT NULL DEFAULT now(),
    ultima_entrada       timestamptz NOT NULL DEFAULT now(),
    senha_trocada_em     timestamptz NOT NULL DEFAULT now(),
    aviso_inatividade_em timestamptz
);
CREATE UNIQUE INDEX usuario_email_idx ON conta.usuario (lower(email));

CREATE TABLE conta.cadastro_pendente (
    email          text        PRIMARY KEY,          -- lower(email)
    email_exibicao text        NOT NULL,             -- como digitado (normalizado)
    senha_hash     text        NOT NULL,
    codigo_hash    bytea       NOT NULL,
    tentativas     smallint    NOT NULL DEFAULT 0,
    expira_em      timestamptz NOT NULL
);

CREATE TABLE conta.codigo (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    finalidade  text        NOT NULL CHECK (finalidade IN ('RECUPERACAO', 'TROCA_EMAIL', 'EXCLUSAO')),
    codigo_hash bytea       NOT NULL,
    dado        text,                                -- novo e-mail, na troca
    tentativas  smallint    NOT NULL DEFAULT 0,
    expira_em   timestamptz NOT NULL,
    usado_em    timestamptz
);

CREATE TABLE conta.sessao (
    token_hash  bytea       PRIMARY KEY,
    usuario_id  bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    criada_em   timestamptz NOT NULL DEFAULT now(),
    expira_em   timestamptz NOT NULL,
    descricao   text                                 -- "Firefox em Linux", derivado do User-Agent na criação
);

CREATE TABLE conta.tentativa_senha (
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE CASCADE,  -- null: e-mail sem conta
    ip_chave    text        NOT NULL,                                          -- IPv4 ou /64
    em          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE conta.envio_email (
    id          bigint      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  bigint      REFERENCES conta.usuario (id) ON DELETE SET NULL,
    tipo        text        NOT NULL,
    enviado_em  timestamptz NOT NULL DEFAULT now(),
    situacao    text        NOT NULL CHECK (situacao IN ('ENVIADO', 'RECUSADO_TETO', 'FALHOU'))
);
```

V10 adds the profile (`nome`, `nascimento`, `uf`, `perfil`) to `conta.usuario` and `conta.cadastro_pendente`; V11 adds
the accepted version of the Terms and the Policy and the moment of acceptance (`aceite_versao`, `aceite_em`). The
migrations also create indexes for the lookups by user, IP and date.

`nexopublico_app` gets `SELECT, INSERT, UPDATE, DELETE` on the `conta` schema (default privileges, as in the others).

### 3.4 Backend

| Layer | Elements |
|---|---|
| `core/model` | `User`, `UserProfile`, `UserSession`, `VerificationPurpose` |
| `core/rule` | `VerificationCode` (generate, compare in constant time), `PasswordPolicy` (length), `NormalizedEmail`, `ProfilePolicy` (minimum age), `PrivacyPolicy` (current version of the documents) |
| `core/port/account` | `UserPort`, `PendingRegistrationPort`, `CodePort`, `SessionPort`, `PasswordAttemptPort`, `PasswordHashPort`, `EmailSendingPort`, `EmailLogPort`, `LeakedPasswordPort` |
| `application/usecases/cases/accounts` | `StartRegistrationUsecase`, `ConfirmRegistrationUsecase`, `SignInUsecase`, `ValidateSessionUsecase`, `ListSessionsUsecase`, `EndSessionUsecase`, `SignOutUsecase`, `StartPasswordRecoveryUsecase`, `ConfirmPasswordRecoveryUsecase`, `StartEmailChangeUsecase`, `ConfirmEmailChangeUsecase`, `StartAccountDeletionUsecase`, `ConfirmAccountDeletionUsecase`, `UpdateProfileUsecase`, `ExportAccountDataUsecase`, `CleanUpAccountsUsecase` (retention), `QueryPublicUsageUsecase` (aggregate statistics); `AccountLimits` (2.5) and `AccountMail` (2.4) |
| `application/service` | `AccountsService` (transactions) |
| `repository/adapter/account` | `UserAdapter`, `PendingRegistrationAdapter`, `CodeAdapter`, `SessionAdapter`, `PasswordAttemptAdapter`, `EmailLogAdapter` |
| `infrastructure/account` | `SmtpEmailSender` (JavaMailSender), `Argon2PasswordHash`, `PwnedPasswordsClient` (k-anonymity, short timeout; unavailable = accept the password and log it), `AccountsProperties` |
| `presentation/api` | `InternalAccountApi` at `/interno/conta/*` (`INTERNO` credential; nothing under `/api`, which stays read-only) |
| `presentation/scheduling` | `AccountCleanup` (daily: pending registrations, codes, expired sessions, retention) |

Internal endpoints (all POST, JSON body, responses with no data that reveals whether the account exists):

```
/interno/conta/cadastro, /cadastro/confirmar         registration and its code → session
/interno/conta/entrada                               sign-in → session | 401 (single message)
/interno/conta/sessao                                validates a session → user
/interno/conta/perfil                                saves the profile and the acceptance
/interno/conta/sessoes, /sessoes/encerrar, /sair     lists and ends sessions
/interno/conta/senha/recuperar, /confirmar           password recovery
/interno/conta/email/trocar, /confirmar              email change
/interno/conta/excluir, /confirmar                   account deletion
/interno/conta/seguimentos, /seguir, /deixar-de-seguir   followed items (C2)
/interno/conta/chaves, /chaves/criar, /chaves/revogar, /uso   API keys and their usage (C3)
/interno/conta/exportar                              JSON with all of the user's data
```

### 3.5 Frontend

| Route (page) | Content |
|---|---|
| `routes/sign-up.tsx` (`/cadastro`) | two steps on the same page: profile, email and password; then the code |
| `routes/sign-in.tsx` (`/entrar`), `recover-password.tsx` (`/recuperar-senha`), `sign-out.tsx` (`/sair`) | forms |
| `routes/account/layout.tsx` (`/conta`) | sessions (index), `perfil`, `seguindo` (C2), `chaves` and `uso` (C3), `dados` (email change and deletion) |
| `routes/follow.tsx` (`/seguir`) | follow and unfollow (POST only) |
| `routes/privacy.tsx` (`/privacidade`), `terms.tsx` (`/termos`) | privacy policy and terms of use |

- `lib/account.server.ts`: reads and writes the cookie, validates the session with the backend once per request
  and exposes the user to the loaders. Without a cookie: no extra call.
- Header: "Entrar" (sign in) or the user's email with a menu. The "Seguir" (follow) button (C2) appears on the
  deputy, proposal, topic and voting-event pages; without an account, it leads to `/entrar` and returns to the page
  afterwards.
- Code field: `inputmode="numeric"`, `autocomplete="one-time-code"`, 6 digits; pasting works.
- No form depends on JavaScript.

### 3.6 Tests and acceptance

- Unit: `VerificationCode` (distribution, comparison), `PasswordPolicy`, `NormalizedEmail`, use cases with
  mocked ports (expired code, sixth attempt, code for another purpose, eleventh wrong password).
- Integration: end-to-end registration with the emails captured in memory (`EmailCapture`); identical responses for
  emails with and without an account; limits from 2.5; deletion removes everything from the `conta` schema;
  retention (`CleanUpAccountsIntegrationTest`).
- Acceptance: on the local stack (Mailpit as the SMTP server), registration with a code, sign-in with only the
  password, ending sessions, email change and deletion; no cookie for anyone who has not signed in (`curl -I` on any
  page).

---

## 4. C2 — Followed items

An account follows deputies, legislative proposals, topics and the Plenary; the news of each followed item shows up
on the site, at `/conta/seguindo`. The first design sent alert emails (daily, or a weekly digest); it was replaced by
the page on the site, and migration V17 dropped the email frequency columns (`frequencia_alertas`,
`alertas_verificados_em`).

### 4.1 What can be followed

| Item | News | Source |
|---|---|---|
| Deputy | roll-call vote recorded; proposal authored or co-authored | `core.voto`, `core.autoria` |
| Legislative proposal | new proceeding; voting event on the proposal | `core.tramitacao`, `core.votacao_proposicao` |
| Proposal topic | new proposal with the topic | `core.proposicao_tema` |
| Plenary voting events | new roll-call voting event | `core.votacao` |

Cap of 50 followed items per account (`FollowUsecase.MAX`). Following an item already followed changes nothing; a
target that does not exist in the database is rejected (404).

### 4.2 Where the news appears

`/conta/seguindo` lists the followed items, each with its news of the last 30 days (`ListFollowsUsecase.WINDOW_DAYS`),
up to 10 per item, the most recent first, as a timeline grouped by day. The first news show up at once and the rest
stay in a `<details>`. Pages served from the shared cache ask `/conta/seguimentos` whether the visitor follows the
item, because that state is personal and cannot go into the cache.

### 4.3 Detecting news

The data loads rewrite `carga_id` on every reload of a year, so news is not detected by data load: it is detected by
the internal identifier, which only grows when a row appears for the first time (`core.votacao.id`,
`core.proposicao.id`) or by the proceeding's sequence (`core.tramitacao.sequencia`). Each follow keeps one mark per
kind (`marca_votacao`, `marca_proposicao`, `marca_tramitacao`), and `NewsPort` returns the facts after the marks and
the new marks.

Only facts dated within the window count: a data load of old years creates new rows, but that is not news for
followers. The marks were the email's "already notified"; on the site, every fact in the window is news, so the
page reads with the marks at zero and the columns stay unused.

### 4.4 Content

Each news item goes in parts, so that the site can lay it out (`NewsPort.NewsItem`): date, kind (vote, authorship,
co-authorship, proposal, proceeding, voting event), title ("PL 5826/2026"), summary, the deputy's vote, outcome,
legislative body and the path of the site page with the fact. `text()` renders it as one sentence, e.g. "Votou Não:
PL 1/2026, rejeitada (CCJC)". Texts go in full; the site clamps them. The deputy's title follows the sex published by
the Chamber, neutral when it is missing.

### 4.5 Data model (V12, changed by V17)

```sql
CREATE TABLE conta.seguimento (
    usuario_id        bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    tipo              text        NOT NULL CHECK (tipo IN ('DEPUTADO', 'PROPOSICAO', 'TEMA', 'PLENARIO')),
    alvo              text        NOT NULL,          -- id da Câmara (deputado, proposição, tema); '' no Plenário
    criado_em         timestamptz NOT NULL DEFAULT now(),
    marca_votacao     integer     NOT NULL DEFAULT 0, -- core.votacao.id já avisado
    marca_proposicao  integer     NOT NULL DEFAULT 0, -- core.proposicao.id já avisado
    marca_tramitacao  integer     NOT NULL DEFAULT 0, -- core.tramitacao.sequencia já avisada (proposição seguida)
    PRIMARY KEY (usuario_id, tipo, alvo)
);
```

### 4.6 Backend and frontend

- `application/usecases/cases/alerts`: `FollowUsecase`, `UnfollowUsecase`, `ListFollowsUsecase`; `AlertsService`;
  `NewsPort` implemented by `NewsAdapter` (one query per kind, ordered by identifier).
- `/interno/conta/seguir`, `/deixar-de-seguir`, `/seguimentos`.
- Frontend: "Seguir" (follow) button (POST form to `/seguir`) on the pages listed in 4.1; `/conta/seguindo` with the
  list, the news and "parar de seguir" (stop following).

### 4.7 Tests and acceptance

- Integration (`AlertsIntegrationTest`): following validates the item and does not duplicate it; a followed item shows
  its recent news, the most recent first.

---

## 5. C3 — Personal API key

- On `/conta/chaves`, "Criar chave" (create key), with a name of up to 60 characters: shows `nx_` + 32 random bytes in
  base64url once; stores the prefix (`nx_` plus 8 characters, to identify it in the list) and the SHA-256. Up to 3
  active keys per account; revocable at any time. A revoked key stays recorded (`revogada_em`) until the account is
  deleted.
- Usage: `X-Nexo-Chave` header on `/api/**`. `RateLimitFilter` gets a third key source
  for the bucket: the API key (`chave:<id>`), with its own limit (`NEXO_LIMITE_CHAVE_POR_MINUTO`, default 600, burst
  100). Invalid key: 401 without spending the key's bucket; the originating IP spends one token, as with the internal password.
- Validation uses a 1-minute cache (hash → id, revoked?), so the database is not queried on every request.
- The dataset download quota (15/h) becomes per key when one is sent.
- Usage per key and per day (UTC), accumulated in memory and written in batches; `/conta/uso` shows the requests per
  day. Queries without a key count toward the IP limit and are not attributed to the account.
- Tables `conta.chave_api (id, usuario_id, nome, prefixo, hash, criada_em, ultimo_uso, revogada_em)` (V14;
  `ultimo_uso` updated at most once per minute) and `conta.uso_chave_api (chave_id, dia, requisicoes)` (V15).
- API documentation (OpenAPI): optional `X-Nexo-Chave` security scheme.

---

## 6. C4 — AI reports (removed)

Reports generated by a language model with the user's own API key were designed and implemented, then removed from
the product. Migration V13 created the table of saved reports (`conta.relatorio`, described in the former subsection
6.8), and V16 dropped it.

---

## 7. Variables

| Variable | Where | Use |
|---|---|---|
| `NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA` | backend | email service |
| `NEXO_EMAIL_REMETENTE` | backend | e.g. `NexoPúblico <nao-responda@nexopublico.app.br>` |
| `NEXO_EMAIL_TETO_DIARIO` | backend | 2.4 (default 250) |
| `NEXO_EMAIL_PRIVACIDADE` | backend and frontend | privacy contact in the emails and in the legal documents |
| `NEXO_SEGREDO_CODIGOS` | backend | HMAC of the codes (32 random bytes) |
| `NEXO_VERIFICAR_SENHA_VAZADA` | backend | leaked-password lookup (default on; off only where the API cannot be reached) |
| `NEXO_LIMITE_CHAVE_POR_MINUTO`, `NEXO_LIMITE_CHAVE_RAJADA` | backend | C3 |
| `NEXO_TURNSTILE_CHAVE`, `NEXO_TURNSTILE_SEGREDO` | frontend | Turnstile on registration and recovery (2.5) |
| `NEXO_CONTAS` | backend and frontend | turns on the account features (off: the account pages respond 404) |

---

## 8. Decisions

| Id | Decision | Choice | Recorded consequence |
|---|---|---|---|
| D-1 | Server | A single x86 KVM VPS in Brazil (Hostear) | one machine runs everything (2.1); daily off-server backup and a documented restore |
| D-2 | Email service | Brevo, over SMTP | daily cap in the code (2.4); switching services means changing the SMTP variables |
| D-3 | Off-server backup | Cloudflare R2 | `rclone` with `crypt`; DNS and backup with the same provider |
| D-4 | 6-digit code | only at registration (and for recovery, email change and deletion) | sign-in without a second factor: limits per account and per IP, rejection of leaked passwords and a list of sessions that can be ended (2.5, 3.1) |
| D-7 | Inactive accounts | deleted after 12 months without sign-in, with a warning 30 days before | people who only use the site during election periods may lose their account between cycles |

D-5 and D-6 concerned the AI reports (section 6) and no longer apply.

---

## 9. Risks and limitations

| Risk | Effect | Mitigation |
|---|---|---|
| The email service's daily quota runs out | codes are not sent | cap in the code below the quota (2.4), codes have priority, service switch via variables |
| Emails land in spam | registration cannot be completed | SPF, DKIM, DMARC; plain text; fixed sender |
| Registration abused to send emails to third parties | domain reputation | limits from 2.5; Turnstile; the same response in every case |
| Password reused from another site (sign-in without a code, D-4) | access to someone else's account: follows, profile, API key | rejection of leaked passwords at registration and on change; limits per account and per IP; session list |
| Database leak | emails and profiles exposed | only hashes of passwords, codes, tokens and keys; encrypted backup on R2 (`rclone crypt`) |
| A single server | unavailability if the server fails | daily off-server backup; documented restore; external monitoring |
