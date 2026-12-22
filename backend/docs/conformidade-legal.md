# Legal compliance — Terms of Use and Privacy Policy

Legal basis for the documents published at `/termos` and `/privacidade` (frontend: `app/routes/terms.tsx`,
`app/routes/privacy.tsx`, numbered by `app/components/legal-document.tsx`), the decisions taken, the sources checked
and the correspondence between what the documents state and what the system does.

This document records the reasoning used when drafting. It does not replace a legal opinion: review by a lawyer is
among the open items (section 6). User accounts, to which most of the personal data below refers, are disabled in the
public deployment (`NEXO_CONTAS=false`); the documents are published anyway, because they also cover visitors.

## 1. Current version

| Item | Value | Where |
|---|---|---|
| Version of both documents | `2026-12-22` | `core/rule/PrivacyPolicy.VERSION` (backend) and `TERMS_VERSION` in `app/lib/terms.ts` (frontend) |
| Record of acceptance | accepted version and its date and time, per account | `conta.usuario.aceite_versao` and `aceite_em` (V11) |

**How to change a document:**
1. Edit the text in `terms.tsx` or `privacy.tsx`.
2. Change the version in **both** places above to the publication date.
3. Publish. Every account with another version is sent to `/conta/perfil` and continues only after accepting again
   (`UpdateProfileUsecase`; `incompleteAccount` in the frontend). This meets art. 8º, § 6º, of the LGPD: a change of
   purpose, form, duration, controller or sharing must be prominently disclosed, and the data subject may revoke
   consent.
4. If what is processed changes (data, retention period, processor), update section 4 of this document.

Clause numbers below are those rendered on the pages (position in the clause list).

## 2. Applicable legislation and verification

The provisions were checked on 2026-10-21 against the consolidated text on the Planalto website and, for the ANPD
resolutions, against secondary sources (law firms), because the full text was not obtained from the Diário Oficial
(Official Gazette).

| Law or regulation | Provisions used | Source checked |
|---|---|---|
| Lei nº 13.709/2018 (LGPD, the Brazilian General Data Protection Law) | arts. 5º, 7º (I, II, V, VI, IX; §§ 3º and 7º), 8º (§§ 2º, 5º and 6º), 9º (§ 3º), 14, 16, 18 (items I to IX; §§ 1º and 5º), 19, 20, 33 (II, "b"), 41, 46, 48 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm) |
| Lei nº 12.965/2014 (Marco Civil da Internet, the Brazilian Internet Civil Rights Framework) | arts. 7º (IX and X), 15 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm) |
| Decreto nº 8.771/2016 (regulation of the Marco Civil) | art. 13 (items and § 2º) | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2016/decreto/d8771.htm) |
| Lei nº 15.211/2025 (Estatuto Digital da Criança e do Adolescente, the Digital Statute of Children and Adolescents) | arts. 1º, 3º, 5º, 13, 14, 26, 39; in force since 2026-03-17 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2025/lei/l15211.htm) |
| Lei nº 12.527/2011 (Lei de Acesso à Informação, the Access to Information Law) | basis for the Chamber publishing the data | cited, not transcribed |
| Lei nº 8.078/1990 (Código de Defesa do Consumidor, the Consumer Protection Code) | application "no que couber" (where applicable); venue at the user's domicile | cited, not transcribed |
| Resolução CD/ANPD nº 2/2022 (small-scale processing agents) | exemption from appointing a DPO (encarregado) when a communication channel exists; simplified record; doubled deadlines | secondary source (law firm) |
| Resolução CD/ANPD nº 15/2024 (security incidents) | notification within 3 business days (doubled for small-scale agents) | secondary source (law firm) |
| Resolução CD/ANPD nº 19/2024 (international transfer) | standard contractual clauses; adaptation by 2025-08-23 | secondary source (law firm) |

## 3. Decisions

| Decision | Choice | Basis |
|---|---|---|
| Minimum age for an account | 18 years (`ProfilePolicy.MIN_AGE`) | At 16, the service would be "de acesso provável" (likely to be accessed) by adolescents (Lei 15.211/2025, art. 1º) and would have to offer parental supervision and age verification beyond self-declaration. The public site stays open to everyone without signing up. |
| Data protection officer (DPO, encarregado) | Exempted; channel `privacidade@nexopublico.app.br` (`NEXO_EMAIL_PRIVACIDADE`) | Res. CD/ANPD 2/2022, for small-scale processing agents (includes a natural person acting as controller); LGPD, art. 41, § 3º |
| Legal basis for the account itself and its emails | Performance of a contract (art. 7º, V) | Identification, authentication, session and the emails needed by the account (codes, security and inactivity notices) |
| Legal basis for the profile (name, date of birth, state (UF), usage profile) | Consent (art. 7º, I), with prominent notice that it is a condition for the account (art. 9º, § 3º; Marco Civil, art. 7º, IX) | Purpose: aggregate audience statistics. Consent is revoked by deleting the account. |
| Proof of consent | Version and moment of acceptance stored per account | LGPD, art. 8º, § 2º (the burden of proof lies with the controller) |
| Legal basis for followed items | Consent (art. 7º, I), given when following each item and revocable in Minha conta (My account) | Opt-in per item; the news appears only on the site, no email is sent; following is not required to keep an account |
| Security, abuse prevention and visit counting | Legitimate interest (art. 7º, IX) | IP and User-Agent processed transiently; no IP is stored for visit counting (daily-salted hash, salt kept only in memory) |
| Access logs (Marco Civil, art. 15) | Does not apply: the controller is a natural person without economic purposes | Art. 15 applies to legal entities with economic purposes; court orders and precautionary requests (§§ 1º and 2º) remain possible. |
| Data minimization (Decreto 8.771/2016, art. 13, § 2º) | Shortest possible retention; visitors' IPs only in memory | Retention periods in section 4 |
| Third-party personal data published by the Chamber | Processed for transparency and social oversight (LGPD, art. 7º, §§ 3º and 7º; LAI) | Suppliers with a CPF (individual taxpayer ID) left out of the sitemap, previews and feeds, pages not indexed, and CPF masked in downloads (decision D-4 of [`spec-circulacao.md`](spec-circulacao.md)) |
| International transfer | Art. 33, under the processors' data processing addenda (Cloudflare DPA 6.4; Brevo only with accounts on) | The standard clauses of Res. 19/2024 are not claimed: Cloudflare's DPA has only the EU clauses (section 6) |
| Venue | The user's domicile | Favorable to the user and compatible with the CDC |
| Publication of audience statistics and usage metrics | Only groups with 5 accounts or more, smaller ones added up under "Outros" (Others); a feature used by fewer than 5 accounts is not published | `QueryPublicUsageUsecase.MIN`, `PublishedGroups`, `AccountFeatureUsage` |

## 4. What the documents state and where it is in the system

Every statement must remain true. When changing the code below, review the text.

### 4.1 Privacy Policy

| Statement (clause) | Implementation |
|---|---|
| Visitors: IP and User-Agent processed transiently, not stored in association with the visitor (3) | `lib/visits.server.ts` (frontend); `DailySalt` and `V6__contagem_de_visitas.sql` (only daily-salted hashes, deleted when the salt changes); rate limits in memory |
| Account data: name, email, date of birth, state (UF), usage profile, password as an irreversible hash, sessions, IP of authentication attempts, sending logs, acceptance, followed items, API keys (3) | `V9__contas.sql`, `V10__perfil_usuario.sql`, `V11__aceite_e_publico.sql`, `V12__alertas.sql`, `V14__chaves_api.sql` (key kept only as SHA-256 and prefix); password in Argon2id (`Argon2PasswordHash`) |
| Suppliers who are natural persons: no sitemap, no indexing, no preview or feed; CPF partially masked in downloads (4) | `IndexQueryAdapter` (CNPJ only), `server/sharing.server.ts` and `routes/supplier.tsx` (`noindex`) in the frontend, `exportacao/despesas.sql`; decision D-4 of `spec-circulacao.md` |
| Purposes and legal bases (5) | Section 3 of this document |
| Following an item is opt-in and revocable; news only in Minha conta (5) | `FollowUsecase`, `UnfollowUsecase`, `ListFollowsUsecase`; no alert emails (`V17__remove_alertas_por_email.sql`) |
| Statistics by state, age band and usage profile only for groups of 5 or more; smaller groups under "Outros"; features used by fewer than 5 accounts not published (5) | `QueryPublicUsageUsecase`, `PublishedGroups`; `GET /api/sobre/publico` |
| Accounts only from age 18; an account found to break the rule is removed (6) | `ProfilePolicy.MIN_AGE` and `MIN_AGE` in `app/lib/profile.ts` reject a younger date of birth; removal after a false declaration is a manual action |
| Processors: Hostear Brasil LTDA (Brazil), Sendinblue SAS / Brevo (France), Cloudflare, Inc. (USA and global network), including Turnstile when enabled (7) | Decisions D-1 to D-3 of [`spec-contas-ia-infra.md`](spec-contas-ia-infra.md); `implantacao/` |
| International transfer described without claiming the ANPD standard clauses (8) | Cloudflare DPA 6.4 (checked 2026-12-22: EU clauses only, no Brazil annex) |
| Only cookie: `__Host-nexo_sessao`, 30 days, renewed on use, removed on sign-out; theme and text size kept only in the browser (9) | `app/lib/account.server.ts`; `AccountSessions.VALIDITY`, `ValidateSessionUsecase`; `localStorage` in `components/layout.tsx` and `components/account.tsx` |
| Unconfirmed registration and codes: up to 24 h; sessions: 7 days after ending or expiring; IP of attempts: 1 day; sending logs: 90 days, unlinked on deletion (10) | `CleanUpAccountsUsecase`, run daily at 04:30 by `AccountCleanup`; `ON DELETE SET NULL` on `conta.envio_email` (V9) |
| Followed items and keys: until removed by the user or the account is deleted; revoked keys kept until deletion (10) | `ON DELETE CASCADE` in V12 and V14; `revogada_em` |
| 12 months without sign-in: notice 30 days before deletion (10) | `CleanUpAccountsUsecase.INACTIVITY`, `DEADLINE_AFTER_NOTICE` |
| Immediate deletion on request (10) | `ConfirmAccountDeletionUsecase`; `ON DELETE CASCADE` (V9) |
| Backups up to 14 days (10) | `implantacao/README.md`, backups: daily `pg_dump` kept 14 days on the server (`find -mtime +14`), in a folder readable only by root; no copy off the server |
| Passwords, sessions, codes and API keys stored only as hashes; leaked-password check without sending the password; attempt and code-request limits; account data in a separate schema (11) | `Argon2PasswordHash`, `VerificationCode` (HMAC), `GeneratedApiKey`, `PwnedPasswordsClient` (k-anonymity), `AccountLimits`, `SignInUsecase`; schema `conta` |
| Access, correction, export and deletion in Minha conta (12) | `/conta/dados` (export and deletion), `/conta/perfil`; `ExportAccountDataUsecase` and `InternalAccountController.export` (includes followed items and keys) |
| New acceptance when the version changes (13) | `PrivacyPolicy`, `UpdateProfileUsecase`, `incompleteAccount` |

### 4.2 Terms of Use

| Statement (clause) | Implementation |
|---|---|
| Account optional and only from age 18; deletion at any time in Minha conta (5) | `ProfilePolicy.MIN_AGE`; `/conta/dados` |
| Automated use through the public API or the download files (6) and technical limits on both (7) | `RateLimitFilter` (120 requests per minute, burst 40, per IP); `DownloadsPerClient` (15 files per hour) |
| Processed database under CC BY 4.0, with attribution to NexoPúblico and the Chamber (7) | `DataMapper` (license in `/api/dados`), `datapackage.json`; decision D-2 of `spec-circulacao.md` |
| Personal API key shown once, revocable by the user; own request limit (8) | `CreateApiKeyUsecase`, `RevokeApiKeyUsecase`; `NEXO_LIMITE_CHAVE_POR_MINUTO` |
| Accounts inactive for 12 months are deleted (12) | `CleanUpAccountsUsecase` |
| Account communications sent to the registered email; contact address (13) | `AccountMail`; `NEXO_EMAIL_PRIVACIDADE` |
| New acceptance of relevant changes; refusal blocks the account (14) | `UpdateProfileUsecase`, `incompleteAccount` (redirect to `/conta/perfil`) |
| Brazilian law, CDC where applicable, venue at the user's domicile (16) | Section 3 |

## 5. Points for the legal review

1. Consent as the legal basis combined with a mandatory profile to have an account (art. 9º, § 3º): assess whether
   performance of a contract or legitimate interest would be more appropriate for some of the data.
2. Classification of the controller (a natural person) as a small-scale processing agent and the DPO exemption.
3. The statement that art. 15 of the Marco Civil does not apply.
4. Handling of the CPF of suppliers who are natural persons shown on the site (the downloadable datasets already mask
   it).
5. Limitation of liability clauses in light of the CDC.

## 6. Legal open items

- legal review of both documents before enabling accounts in production;
- the Policy no longer claims the standard clauses of Res. CD/ANPD 19/2024 (Cloudflare's DPA 6.4 has only the EU
  clauses); to claim art. 33, II, "b", sign the ANPD clauses with Cloudflare (and Brevo, before enabling accounts), or
  wait for them to add the clauses to their addenda (Hostear is in Brazil: no international transfer);
- keep the simplified record of processing operations (Res. CD/ANPD 2/2022).
