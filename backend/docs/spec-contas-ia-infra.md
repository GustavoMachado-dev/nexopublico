# NexoPúblico — accounts, followed items, API keys and infrastructure

The features that identify a user (account, followed items, personal API key) and the infrastructure that runs
NexoPúblico. Layers and names follow [`arquitetura.md`](arquitetura.md); the frontend conventions are in
[`frontend/README.md`](../../frontend/README.md). [`spec-circulacao.md`](spec-circulacao.md) (section 1.2) keeps
personal data out of the public features; this document is where it is handled.

**Status.** C1, C2 and C3 are implemented and tested, behind `NEXO_CONTAS` (default `false`). They are **disabled in the
public deployment**: there, the backend does not register `/interno/conta/*` or the API-key filter, and the account pages
respond 404. The rest of the site does not depend on them.

---

## 0. Summary

| Id | Feature | Benefit for the user |
|---|---|---|
| I0 | Infrastructure | Site online on a single server, with backups off the server |
| C1 | Account: unique email and password; 6-digit code at registration and for recovery, email change and deletion | Identity for the features below |
| C2 | Followed items | News of followed deputies, proposals, topics and Plenary voting events on one page of the site |
| C3 | Personal API key | Own request limit, independent of the IP |
| C4 | AI reports | Removed (section 6) |

---

## 1. Goal, scope and principles

### 1.1 Goal

Give frequent users a reason to come back (followed items and their news) and a way to use the API without hitting the
per-IP limit (personal key), without adding servers.

### 1.2 Out of scope

- Social login (Google, GitHub): more dependencies and third-party data.
- Payment, plans or paid quotas.
- Alert emails: the news of followed items is shown on the site (section 4).
- Features based on language models (section 6).
- Public comments, public profiles or any user content visible to others.

### 1.3 Principles

1. **People without an account lose nothing.** Browsing, citing, downloading, embedding and feeds need no login.
2. **Minimal personal data.** Email, password hash, what the person follows and a short profile (name, date of birth,
   state, usage profile) used only for aggregate audience statistics published in groups of 5 accounts or more
   ([`conformidade-legal.md`](conformidade-legal.md)). No phone number or ID document. No browsing data linked to the
   account.
3. **One server.** External services are limited to DNS and edge (Cloudflare), transactional email and off-server
   backup storage, and every external quota has a cap in the code (section 2.4).
4. **Facts in emails too.** Dates and sources; no evaluation of people.
5. **Works without JavaScript.** Registration, sign-in, following and API keys are plain forms.

---

## 2. Cross-cutting decisions

### 2.1 Infrastructure (I0)

A single server with Docker Compose (Postgres, backend, frontend, Caddy) behind Cloudflare, on
`nexopublico.app.br`. [`implantacao/README.md`](../implantacao/README.md) has the steps; `compose.yaml`, `Caddyfile` and
`.env.exemplo` explain each choice in their comments.

| Need | Choice | Limit that matters |
|---|---|---|
| **Server** (Postgres, backend, frontend, Caddy, data loads) | One x86 KVM VPS in Brazil (D-1) | memory: every container has a `mem_limit` in `implantacao/compose.yaml`, whose comments explain the split |
| **DNS, edge TLS, CDN, protection** | Cloudflare | cache and rate-limit rules |
| **Transactional email** (codes, notices) | SMTP service (D-2) | the service's daily quota: the code keeps a configurable cap below it (2.4) |
| **Receiving email** (privacy channel) | Cloudflare Email Routing: `privacidade@` forwarded to the maintainer's inbox | only receives and forwards |
| **Backup** | Daily `pg_dump -Fc` on the server, in a folder readable only by root (D-3) | 14 days kept; lost with the server's disk |
| **Images** | Built on the server (`docker compose build`, one at a time) | building uses the server's memory |

With the years 2008 to 2026 loaded, the disk holds about 16 GB (database, Chamber files and Docker images).

Email DNS for the sender domain: SPF and DKIM from the sending service and DMARC (`p=none`, then `p=quarantine` after a
few weeks without failures); without them, the codes land in spam. Steps in
[`implantacao/contas-email.md`](../implantacao/contas-email.md).

### 2.2 The `conta` schema

User data lives in its own schema, `conta`, separate from `core` (Chamber data), `leitura` (aggregates) and `controle`
(data loads, visits). Exporting or deleting everything about a user touches one schema, and it can be backed up or
restricted separately. Today `nexopublico_app` gets the same default privileges as in the other schemas
(`implantacao/postgres/01-papeis.sh`).

### 2.3 Session: the site's server mediates

The browser never calls the API as a signed-in user. It talks to the site's server (backend for frontend), which keeps
the session in a cookie and calls the backend with the `INTERNO` credential and the session token
(`frontend/app/lib/account.server.ts`).

- **Cookie:** `__Host-nexo_sessao`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, no `Domain`; value: a random
  32-byte token (base64url). Only signed-in users receive it.
- **Server:** stores only the SHA-256 of the token (`conta.sessao`), valid for 30 days and renewed on use
  (`AccountSessions`, `ValidateSessionUsecase`); revocable one by one, all at once, and on password change.
- **CSRF:** every account action is a POST; besides `SameSite=Lax`, the server checks that `Origin` (or, without it,
  `Referer`) matches the site, and rejects the request when neither is present (`infra/http/origin.server.ts`).
- **Cache:** a response to a request with a session cookie is `Cache-Control: private, no-store`. Shared queries are
  unchanged, because they do not depend on the user.
- **Visitors:** visit counting stays cookie-free; the privacy policy states that the session cookie is the only cookie
  and exists only for signed-in users.

### 2.4 Transactional email and caps

- **Port** `EmailSendingPort` (`core/port/account`), implemented by `SmtpEmailSender` (`infrastructure/account`) with
  `spring-boot-starter-mail`. Switching services means changing the SMTP variables (section 7).
- **Global daily cap** (`NEXO_EMAIL_TETO_DIARIO`, default 250, below the service's quota), enforced by `AccountMail`:
  - codes for existing accounts (recovery, email change, deletion) may use the whole cap;
  - registration codes and notices stop at the cap minus a reserve (`emailReservaCodigos`, 50). Anyone can start a
    registration for any address, so a wave of registrations cannot use up the codes of someone who lost the password;
  - a code that does not fit, or fails to send, answers 503 ("Serviço temporariamente indisponível") with
    `Retry-After`; a notice that does not fit is dropped and logged.

  The log warns once a day when half of the cap is used.
- **Log** of each send in `conta.envio_email` (type, date, status), without the content.
- **Format:** plain text and minimal HTML; sender from `NEXO_EMAIL_REMETENTE`.

### 2.5 Abuse protection

| Point | Limit | Why |
|---|---|---|
| Code requests per email (registration, recovery, email change, deletion) | 5 per hour, at least 60 s apart | prevents using the site to flood third parties' inboxes |
| Code requests per IP (IPv6 by /64) | 20 per hour | same, with different emails |
| Code requests per IPv6 /48 | 60 per hour, across its /64 prefixes | whoever holds a /48 has 65,536 /64 prefixes |
| New-password validations at registration, per IP (and per /48) | 20 per hour (60 per /48), before the leaked-password lookup and the hash | each validation costs up to 3 s of waiting for Pwned Passwords plus an Argon2 hash |
| Failed password attempts per account | 10 per 15 min, then 429 with `Retry-After: 900` | password guessing; with no code at sign-in (D-4), this limit and the rejection of leaked passwords are the main protection |
| Failed password attempts per IP | 30 per 15 min, across all accounts | the same password tried on many accounts |
| Code attempts | 5 per code; the code is then invalid | 6 digits = 1 million combinations |
| Password recovery confirmation | the code is checked before the new password and spent only after the password is accepted | the lookup and the hash run only for whoever holds the code, and a rejected password does not spend it |
| Bots on registration and recovery (optional) | Cloudflare Turnstile, checked by the site's server before calling the backend (`NEXO_TURNSTILE_CHAVE`, `NEXO_TURNSTILE_SEGREDO`) | per-IP limits do not stop someone with many addresses from using up the daily email cap |
| Registrations per IP | 5 per day | mass account creation |
| Responses | identical whether or not the email has an account | do not reveal who has an account |

Code-request, password-validation and registration counters live in memory (`AccountLimits`, Caffeine), like
`RequestsPerClient`; password
and code attempts live in the database, because they must survive restarts. A sign-in with an unknown email still
computes a dummy hash, so timing does not reveal whether the account exists.

### 2.6 LGPD

- **Legal basis and policy text:** [`conformidade-legal.md`](conformidade-legal.md) records the legal basis of each
  processing and maps the Terms of Use and the Privacy Policy to the code.
- **Rights on the site:** export the data (JSON) and delete the account. Deletion removes the user, sessions, follows and
  keys immediately; email sending records lose the link to the user and are deleted after 90 days.
- **Retention** (`CleanUpAccountsUsecase`, daily at 04:30 by `AccountCleanup`): expired pending registrations and codes,
  24 h after expiry; expired sessions, after 7 days; IPs of password attempts, after 1 day; an account with no sign-in for
  12 months (D-7) receives a warning email and is deleted 30 days later if there is still no sign-in.
- **Controller:** the person responsible for the project (a natural person), named in the policy.

---

## 3. C1 — Account

### 3.1 Flows

**Registration**
1. `/cadastro`: profile (name, date of birth, state, usage profile), email, password (twice) and acceptance of the Terms
   of Use and the Privacy Policy.
2. The backend stores a pending registration (`conta.cadastro_pendente`: normalized email, password hash, code hash,
   profile, accepted version, expiry) and sends the code. If the email already has an account, it sends a warning to
   that address instead ("someone tried to create an account with this email"), and the screen shows the same message in
   both cases.
3. Second step on the same page: the code, valid for 10 minutes and 5 attempts. Correct: creates the user, opens the
   session and redirects to `/conta`.

**Sign-in** (D-4: no code)
1. `/entrar`: email and password. Wrong password or nonexistent account: the same message.
2. Correct password: opens the session. The protection is the password policy (3.2), the rejection of leaked passwords
   and the attempt limits (2.5).
3. `/conta` lists the active sessions (browser, date); any of them can be ended, and changing the password ends all.

**Recover password:** email → code → new password → all sessions ended.

**Change email:** current password + new email → code sent to the new address → change; notice to the old one.

**Delete account:** password + code → immediate deletion (2.6).

**New terms:** an account without a profile, or without acceptance of the current version of the documents, is sent to
`/conta/perfil` and continues only after saving it.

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
    B-->>S: user created, session token
    S-->>N: Set-Cookie __Host-nexo_sessao
    Note over N,B: Later sign-ins: email and password, no code.
```

### 3.2 Rules

- **Unique email:** normalized (trimmed, domain lowercased; the local part is kept as typed, because some providers are
  case-sensitive) and unique case-insensitively (index on `lower(email)`).
- **Password:** 10 to 128 characters, no composition rules (NIST SP 800-63B). Rejected if it appears in leaked-password
  lists (Pwned Passwords k-anonymity: only the first 5 characters of the SHA-1 leave the server; 3 s timeout; if the
  service is unavailable, the password is accepted and the failure logged). Hashed with Argon2id
  (`Argon2PasswordHash`, Spring Security 5.8 defaults: 19 MiB, 2 iterations, 1 thread).
- **Code:** 6 digits from `SecureRandom`, stored as HMAC-SHA-256 with a server secret (`NEXO_SEGREDO_CODIGOS`), valid
  for 10 minutes, 5 attempts, single use, compared in constant time. A new code invalidates the previous one for the same
  purpose.
- **Purposes:** `CADASTRO`, `RECUPERACAO`, `TROCA_EMAIL`, `EXCLUSAO`; a code for one purpose does not work for another.
- **Minimum age:** 18 (`ProfilePolicy.MIN_AGE`; the reason is in `conformidade-legal.md`).

### 3.3 Data model (V9, V10, V11)

`V9__contas.sql` creates the schema and the tables `usuario`, `cadastro_pendente`, `codigo`, `sessao`,
`tentativa_senha` and `envio_email`, with indexes for the lookups by user, IP and date. The choices that matter:

- `usuario.email` is unique on `lower(email)`; `cadastro_pendente` is keyed by the lowercased email and keeps the typed
  form for display.
- Only hashes are stored: `senha_hash` (Argon2id), `codigo_hash` (HMAC), `sessao.token_hash` (SHA-256).
- `codigo`, `sessao` and `tentativa_senha` cascade on user deletion; `envio_email.usuario_id` is set to null, so the
  sending log outlives the account without identifying it.
- `tentativa_senha.ip_chave` holds the IPv4 address or the IPv6 /64.

`V10__perfil_usuario.sql` adds the profile (`nome`, `nascimento`, `uf`, `perfil`) and `V11__aceite_e_publico.sql` the
accepted version of the documents and its moment (`aceite_versao`, `aceite_em`).

### 3.4 Backend

| Layer | Elements |
|---|---|
| `core/model` | `User`, `UserProfile`, `UserSession`, `VerificationPurpose` |
| `core/rule` | `VerificationCode`, `PasswordPolicy`, `NormalizedEmail`, `ProfilePolicy`, `PrivacyPolicy` (current version of the documents) |
| `core/port/account` | `UserPort`, `PendingRegistrationPort`, `CodePort`, `SessionPort`, `PasswordAttemptPort`, `PasswordHashPort`, `EmailSendingPort`, `EmailLogPort`, `LeakedPasswordPort` |
| `application/usecases/cases/accounts` | one use case per flow in 3.1 (`StartRegistrationUsecase` … `ConfirmAccountDeletionUsecase`), plus `UpdateProfileUsecase`, `ExportAccountDataUsecase`, `CleanUpAccountsUsecase`, `QueryPublicUsageUsecase` (aggregate statistics); `AccountLimits` (2.5), `AccountMail` (2.4) |
| `application/service` | `AccountsService` (transactions) |
| `repository/adapter/account` | `UserAdapter`, `PendingRegistrationAdapter`, `CodeAdapter`, `SessionAdapter`, `PasswordAttemptAdapter`, `EmailLogAdapter` |
| `infrastructure/account` | `SmtpEmailSender`, `Argon2PasswordHash`, `PwnedPasswordsClient`, `AccountsProperties` |
| `presentation/api` | `InternalAccountApi` at `/interno/conta/*` (`INTERNO` credential; nothing under `/api`, which stays read-only) |
| `presentation/scheduling` | `AccountCleanup` |

Internal endpoints (all POST with a JSON body; no response reveals whether an account exists):

```
/cadastro, /cadastro/confirmar                       registration and its code → session
/entrada                                             sign-in → session | 401 (single message)
/sessao                                              validates a session → user
/perfil                                              saves the profile and the acceptance
/sessoes, /sessoes/encerrar, /sair                   lists and ends sessions
/senha/recuperar, /senha/recuperar/confirmar         password recovery
/email/trocar, /email/trocar/confirmar               email change
/excluir, /excluir/confirmar                         account deletion
/seguimentos, /seguir, /deixar-de-seguir             followed items (C2)
/chaves, /chaves/criar, /chaves/revogar, /uso        API keys and their usage (C3)
/exportar                                            JSON with all of the user's data
```

### 3.5 Frontend

| Route | Content |
|---|---|
| `/cadastro` (`routes/sign-up.tsx`) | two steps on one page: profile, email and password; then the code |
| `/entrar`, `/recuperar-senha`, `/sair` | forms |
| `/conta` (`routes/account/layout.tsx`) | sessions (index), `perfil`, `seguindo` (C2), `chaves` and `uso` (C3), `dados` (export, email change, deletion) |
| `/seguir` (`routes/follow.tsx`) | follow and unfollow (POST only) |
| `/conta/exportar`, `/conta/seguimentos` (`app/resources/`) | the JSON export; whether the visitor follows an item (2.3, 4.2) |

- `lib/account.server.ts` reads and writes the cookie, validates the session with the backend once per request and
  exposes the user to the loaders. Without a cookie, no extra call.
- The sidebar shows "Entrar" or "Minha conta" with the email. The "Seguir" button appears on the deputy and proposal
  pages, on the proposals listing filtered by topic and on the voting-events listing (Plenary); without an account it
  leads to `/entrar` and back.
- The code field uses `inputmode="numeric"` and `autocomplete="one-time-code"`.

### 3.6 Tests

Unit tests for `VerificationCode`, `PasswordPolicy`, `NormalizedEmail` and the use cases with mocked ports; integration
tests for registration end to end with the emails captured in memory (`EmailCapture`), identical responses with and
without an account, the limits in 2.5, deletion of everything in `conta` and retention
(`CleanUpAccountsIntegrationTest`).

---

## 4. C2 — Followed items

An account follows deputies, legislative proposals, topics and the Plenary; the news of each item shows up on
`/conta/seguindo`. There are no alert emails: the email-frequency columns that `V12__alertas.sql` created were dropped by
`V17__remove_alertas_por_email.sql`.

### 4.1 What can be followed

| Item | News | Source |
|---|---|---|
| Deputy | roll-call vote; proposal authored or co-authored | `core.voto`, `core.autoria` |
| Legislative proposal | new proceeding; voting event on the proposal | `core.tramitacao`, `core.votacao_proposicao` |
| Proposal topic | new proposal with the topic | `core.proposicao_tema` |
| Plenary | new roll-call voting event | `core.votacao` |

Up to 50 followed items per account (`FollowUsecase.MAX`). Following an item twice changes nothing; a target that does
not exist in the database is rejected (404).

### 4.2 Where the news appears

`/conta/seguindo` lists the followed items, each with its news of the last 30 days (`ListFollowsUsecase.WINDOW_DAYS`),
up to 10 per item (`PER_ITEM`), newest first, grouped by day; the first ones are shown and the rest stay in a
`<details>`. Pages served from the shared cache ask `/conta/seguimentos` whether the visitor follows the item, because
that state is personal and cannot be cached.

### 4.3 Detecting news

Data loads rewrite `carga_id` on every reload of a year, so news cannot be detected by data load. It is detected by the
internal identifier, which only grows when a row appears for the first time (`core.votacao.id`, `core.proposicao.id`),
or by the proceeding's sequence (`core.tramitacao.sequencia`). `NewsPort` returns the facts after a set of marks and the
new marks.

Only facts dated within the window count: loading old years creates new rows that are not news. The per-follow marks
(`marca_votacao`, `marca_proposicao`, `marca_tramitacao`) were the "already notified" state of the removed emails; the
page queries with the marks at zero, so every fact in the window is shown and the columns are not used.

### 4.4 Content

Each news item comes in parts so the site can lay it out (`NewsPort.NewsItem`): date, kind (vote, authorship,
co-authorship, proposal, proceeding, voting event), title ("PL 5826/2026"), summary, the deputy's vote, outcome,
legislative body and the path of the page with the fact. `text()` renders it as one sentence, e.g. "Votou Não: PL 1/2026,
rejeitada (CCJC)". Texts go in full; the site clamps them. The deputy's title follows the sex published by the Chamber.

### 4.5 Data model (V12, changed by V17)

```sql
CREATE TABLE conta.seguimento (
    usuario_id        bigint      NOT NULL REFERENCES conta.usuario (id) ON DELETE CASCADE,
    tipo              text        NOT NULL CHECK (tipo IN ('DEPUTADO', 'PROPOSICAO', 'TEMA', 'PLENARIO')),
    alvo              text        NOT NULL,          -- Chamber id (deputy, proposal, topic); '' for the Plenary
    criado_em         timestamptz NOT NULL DEFAULT now(),
    marca_votacao     integer     NOT NULL DEFAULT 0,
    marca_proposicao  integer     NOT NULL DEFAULT 0,
    marca_tramitacao  integer     NOT NULL DEFAULT 0,
    PRIMARY KEY (usuario_id, tipo, alvo)
);
```

### 4.6 Backend and frontend

- `application/usecases/cases/alerts`: `FollowUsecase`, `UnfollowUsecase`, `ListFollowsUsecase`; `AlertsService`;
  `NewsPort` implemented by `NewsAdapter` (one query per kind, ordered by identifier).
- `/interno/conta/seguir`, `/deixar-de-seguir`, `/seguimentos`.
- Frontend: the "Seguir" form (POST to `/seguir`) on the pages in 3.5; `/conta/seguindo` with the news and "parar de
  seguir".

### 4.7 Tests

`AlertsIntegrationTest`: following validates the item and does not duplicate it; a followed item shows its recent news,
newest first; unfollowing removes it.

---

## 5. C3 — Personal API key

- On `/conta/chaves`, "Criar chave" with a name of up to 60 characters shows `nx_` + 32 random bytes in base64url
  once; the database keeps the prefix (`nx_` plus 8 characters, to identify it in the list) and the SHA-256
  (`GeneratedApiKey`, `CreateApiKeyUsecase`). Up to 3 active keys per account, revocable at any time; a revoked key stays
  recorded (`revogada_em`) until the account is deleted.
- Usage: `X-Nexo-Chave` header on `/api/**`. `ApiKeyFilter` resolves the key and `RateLimitFilter` then uses a bucket
  per key (`chave:<id>`) with its own limit (`NEXO_LIMITE_CHAVE_POR_MINUTO`, default 600, burst 100). An invalid key gets
  401 and spends a token from the caller's IP, as a wrong internal password does.
- Validation caches hash → key for 1 minute (`ValidateApiKeyUsecase`), unknown keys included, so the database is not
  queried on every request; `ultimo_uso` is written at most once per minute.
- The dataset download quota (15 per hour) is counted per key when one is sent.
- Usage per key and UTC day is accumulated in memory and flushed every minute (`ApiKeyUsageCounter`); `/conta/uso`
  shows requests per day. Requests without a key count toward the IP and are not attributed to any account.
- Tables `conta.chave_api` (V14) and `conta.uso_chave_api` (V15).
- The OpenAPI document declares the optional `X-Nexo-Chave` security scheme.

Test: `ApiKeysIntegrationTest`.

---

## 6. C4 — AI reports (removed)

Reports generated by a language model with the user's own API key were removed from the product. Migration V13 created
their table (`conta.relatorio`, described in the former subsection 6.8) and V16 dropped it.

---

## 7. Variables

| Variable | Where | Use |
|---|---|---|
| `NEXO_CONTAS` | backend and frontend | turns the account features on (default off: account pages respond 404) |
| `NEXO_SMTP_HOST`, `NEXO_SMTP_PORTA`, `NEXO_SMTP_USUARIO`, `NEXO_SMTP_SENHA` | backend | email service |
| `NEXO_EMAIL_REMETENTE` | backend | sender, e.g. `NexoPúblico <nao-responda@nexopublico.app.br>` |
| `NEXO_EMAIL_TETO_DIARIO` | backend | daily cap (2.4, default 250) |
| `NEXO_EMAIL_PRIVACIDADE` | backend and frontend | privacy contact in the emails and the legal documents |
| `NEXO_SEGREDO_CODIGOS` | backend | HMAC secret of the codes |
| `NEXO_VERIFICAR_SENHA_VAZADA` | backend | leaked-password lookup (default on; off only where the API cannot be reached) |
| `NEXO_LIMITE_CHAVE_POR_MINUTO`, `NEXO_LIMITE_CHAVE_RAJADA` | backend | per-key limit (C3) |
| `NEXO_TURNSTILE_CHAVE`, `NEXO_TURNSTILE_SEGREDO` | frontend | Turnstile on registration and recovery (2.5) |

---

## 8. Decisions

| Id | Decision | Choice | Consequence |
|---|---|---|---|
| D-1 | Server | A single x86 KVM VPS in Brazil (Hostear) | one machine runs everything (2.1); daily backup and a documented restore |
| D-2 | Email service | Brevo, over SMTP | daily cap in the code (2.4); switching services means changing the SMTP variables |
| D-3 | Backup | On the server only (Cloudflare R2 dropped on 2026-12-21: it asks for a card) | no extra provider; the Chamber's data reloads in hours, but visits and accounts would be lost with the disk |
| D-4 | 6-digit code | only at registration and for recovery, email change and deletion | sign-in without a second factor: limits per account and per IP, rejection of leaked passwords and a list of sessions that can be ended (2.5, 3.1) |
| D-7 | Inactive accounts | deleted after 12 months without sign-in, with a warning 30 days before | people who use the site only in election periods may lose their account between cycles |

D-5 and D-6 concerned the AI reports (section 6) and no longer apply.

---

## 9. Risks and limitations

| Risk | Effect | Mitigation |
|---|---|---|
| The email service's daily quota runs out | codes are not sent | cap in the code below the quota (2.4), reserve for existing accounts, service switch by variables |
| Emails land in spam | registration cannot be completed | SPF, DKIM, DMARC; plain text; fixed sender |
| Registration abused to email third parties | domain reputation | limits in 2.5; Turnstile; the same response in every case |
| Password reused from another site (no code at sign-in, D-4) | access to someone else's follows, profile and API keys | rejection of leaked passwords at registration and on change; limits per account and per IP; session list |
| Database leak | emails and profiles exposed | only hashes of passwords, codes, tokens and keys; encrypted off-server backup |
| A single server | unavailability if it fails | daily off-server backup and a documented restore |
