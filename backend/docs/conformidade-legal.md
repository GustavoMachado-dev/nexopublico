# Legal compliance — Terms of Use and Privacy Policy

Legal basis for the documents published at `/termos` and `/privacidade` (frontend: `app/routes/terms.tsx`,
`app/routes/privacy.tsx`, component `app/components/legal-document.tsx`), the decisions taken, the sources
checked and the correspondence between what the documents state and what the system does.

> This document records the reasoning used when drafting. It does not replace a legal opinion: review by a
> lawyer is among the open items (`docs/pendencias.md`).

## 1. Current version

| Item | Value | Where |
|---|---|---|
| Version of both documents | `2026-10-22` (previous: `2026-10-21`) | `core/rule/PrivacyPolicy.VERSION` (backend) and `app/lib/terms.ts` (`TERMS_VERSION`, frontend) |
| Record of acceptance | accepted version and date and time, per account | `conta.usuario.aceite_versao` and `aceite_em` (V11) |

**How to change a document:**
1. Edit the text in `terms.tsx` or `privacy.tsx`.
2. Change the version in **both** places above, to the publication date.
3. Publish. Every account with a different version is taken to `/conta/perfil` and can only continue after
   accepting again (`UpdateProfileUsecase`). This satisfies art. 8º, § 6º, of the LGPD: a change of purpose, form,
   duration, controller or sharing must be prominently disclosed, and the data subject may revoke consent.
4. If what is processed changes (data, retention period, processor), also update section 4 of this document.

**Version history:**

| Version | Change |
|---|---|
| 2026-10-21 | First version: account, profile, audience statistics |
| 2026-10-22 | Email alerts (C2), API keys (C3), AI reports (C4) and usage metrics: new data in the Policy (clauses 3, 5, 10 and 11), new clause 8 (AI reports), new clauses 8 and 9 in the Terms (API key, AI reports), alerts under Communications and limitation of liability. Existing accounts accept again |

## 2. Applicable legislation and verification

The provisions were checked on 2026-10-21 against the consolidated text on the Planalto website and, for the ANPD
resolutions, against secondary sources (law firms), because the full text was not obtained from the Diário Oficial
(Official Gazette).

| Law or regulation | Provisions used | Source checked |
|---|---|---|
| Lei nº 13.709/2018 (LGPD, the Brazilian General Data Protection Law) | arts. 5º, 7º (I, II, V, VI, IX; §§ 3º and 7º), 8º (§§ 2º, 5º and 6º), 9º (§ 3º), 14, 16, 18 (items I to IX; §§ 1º and 5º), 19, 20, 33 (II, "b"), 41, 46, 48 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm) |
| Lei nº 12.965/2014 (Marco Civil da Internet, the Brazilian Internet Civil Rights Framework) | arts. 7º (IX and X), 15 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm) |
| Decreto nº 8.771/2016 (regulation of the Marco Civil) | art. 13 (items and § 2º) | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2016/decreto/d8771.htm) |
| Lei nº 15.211/2025 (Estatuto Digital da Criança e do Adolescente, the Digital Statute of Children and Adolescents) | arts. 1º, 3º, 5º, 13, 14, 26, 39 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2025/lei/l15211.htm); in force since 2026-03-17 ([Olhar Digital](https://olhardigital.com.br/2026/03/17/internet-e-redes-sociais/eca-digital-entra-em-vigor-nesta-terca-saiba-o-que-muda-na-internet-brasileira/)) |
| Lei nº 12.527/2011 (Lei de Acesso à Informação, the Access to Information Law) | basis for the Chamber publishing the data | cited, not transcribed |
| Lei nº 8.078/1990 (Código de Defesa do Consumidor, the Consumer Protection Code) | application "no que couber" (where applicable); venue at the user's domicile | cited, not transcribed |
| Resolução CD/ANPD nº 2/2022 (small-scale processing agents) | exemption from appointing a DPO (encarregado) when a communication channel exists; simplified record; doubled deadlines | [Demarest](https://www.demarest.com.br/conselho-diretor-aprova-regulamento-de-aplicacao-da-lgpd-para-agentes-de-tratamento-de-pequeno-porte/) |
| Resolução CD/ANPD nº 15/2024 (security incidents) | notification within 3 business days (doubled for small-scale agents) | [Mattos Filho](https://www.mattosfilho.com.br/unico/regulamento-incidente-seguranca/) |
| Resolução CD/ANPD nº 19/2024 (international transfer) | standard contractual clauses; adaptation by 2025-08-23 | [Lefosse](https://lefosse.com/noticias/transferencia-internacional-de-dados-prazo-para-adocao-das-clausulas-padrao-da-anpd-se-encerra-em-23-de-agosto/) |

## 3. Decisions

| Decision | Choice | Basis |
|---|---|---|
| Minimum age for an account | 18 years (`ProfilePolicy.MIN_AGE`) | At 16, the service would be "de acesso provável" (likely to be accessed) by adolescents (Lei 15.211/2025, art. 1º) and would have to offer parental supervision and age verification beyond self-declaration. The public site remains open to everyone, without signing up. |
| Data protection officer (DPO, encarregado) | Exempted; channel `privacidade@nexopublico.app.br` (`NEXO_EMAIL_PRIVACIDADE`) | Res. CD/ANPD 2/2022, for small-scale processing agents (includes a natural person acting as controller); LGPD, art. 41, § 3º |
| Legal basis for the profile (name, date of birth, state (UF), usage profile) | Consent (art. 7º, I), with prominent notice that it is a condition for the account (art. 9º, § 3º; Marco Civil, art. 7º, IX) | Purpose: aggregate audience statistics. Consent is revoked by deleting the account. |
| Proof of consent | Version and moment of acceptance stored per account | LGPD, art. 8º, § 2º (the burden of proof lies with the controller) |
| Access logs (Marco Civil, art. 15) | Does not apply: the controller is a natural person without economic purposes | Art. 15 applies to legal entities with economic purposes; court orders and precautionary requests (§§ 1º and 2º) remain possible. |
| Data minimization (Decreto 8.771/2016, art. 13, § 2º) | Shortest possible retention; visitors' IPs kept only in memory | Retention periods in section 4 |
| Third-party personal data published by the Chamber | Processed for transparency and social oversight (LGPD, art. 7º, §§ 3º and 7º; LAI) | Suppliers with a CPF (individual taxpayer ID) left out of the sitemap, previews and feeds, and CPF masked in downloads (decision D-4 of `spec-circulacao.md`) |
| International transfer | Art. 33, II, "b": standard clauses of Res. 19/2024 | Pending confirmation in the processors' contracts (section 6) |
| Venue | The user's domicile | Favorable to the user and compatible with the CDC |
| Publication of audience statistics | Only groups with 5 accounts or more; smaller ones added up under "Outros" (Others) | `QueryPublicUsageUsecase.MIN`, `PublishedGroups` |
| Legal basis for alerts | Consent (art. 7º, I), given when following each item; revocable in Minha conta (My account) and through the one-click link in every email | Opt-in per item, as the specification (2.6) foresaw; sending is not required for the account to exist |
| AI reports | NexoPúblico is neither controller nor processor of the call to Anthropic: it leaves the user's browser, with the user's own key and account | The key never reaches the server (`lib/report/provider.ts`); only public data, without individual expense entries, goes to the browser (`/relatorios/dados`) |
| Usage metrics | Same consent and same threshold as the audience statistics; a feature with fewer than 5 accounts is not published | `QueryPublicUsageUsecase` (`AccountFeatureUsage`) |

## 4. What the documents state and where it is in the system

Every statement in the documents must remain true. When changing the code below, review the text.

| Statement (Policy clause) | Implementation |
|---|---|
| Account data: name, email, date of birth, state (UF), profile, password as an irreversible hash, sessions, IP of attempts, sending logs, acceptance (3) | `V9__contas.sql`, `V10__perfil_usuario.sql`, `V11__aceite_e_publico.sql`; password in Argon2id (`Argon2PasswordHash`) |
| Alerts, saved reports and API keys (3) | `V12__alertas.sql`, `V13__relatorios.sql`, `V14__chaves_api.sql` (key stored only as SHA-256 and prefix) |
| Supplier CPF left out of the sitemap, previews and feeds; masked in downloads (4) | `spec-circulacao.md`, decision D-4 |
| Alerts with consent, revocable from the email (5) | `FollowUsecase`; `UnsubscribeUsecase` and `UnsubscribeToken`; `List-Unsubscribe` headers in `SmtpEmailSender`; `/descadastro` page |
| Statistics and usage metrics only with groups of 5 or more (5) | `QueryPublicUsageUsecase`, `PublishedGroups`; `GET /api/sobre/publico` |
| Accounts only from age 18 (6) | `ProfilePolicy.MIN_AGE`; `app/lib/profile.ts` (`MIN_AGE`) |
| Processors: Hostear Brasil LTDA (Brazil), Sendinblue SAS/Brevo (France), Cloudflare, Inc. (USA) (7) | Decisions D-1 to D-3 of `spec-contas-ia-infra.md`; `implantacao/` |
| AI reports: call from the browser to Anthropic, with the user's key; nothing saved unless requested (8) | `app/lib/report/provider.ts`; CSP for `/relatorios` in the `Caddyfile`; `SaveReportUsecase` (only the data's origin) |
| Single cookie `__Host-nexo_sessao`, 30 days, renewed; Anthropic key only in browser storage (10) | `app/lib/account.server.ts`; `AccountSessions.VALIDITY`; `app/routes/reports.tsx` (`sessionStorage`, or `localStorage` with "Lembrar" (Remember)) |
| Unconfirmed registration and codes: up to 24 h; sessions: 7 days after expiring; IP of attempts: 1 day; sending logs: 90 days (11) | `CleanUpAccountsUsecase`, scheduled in `AccountCleanup` (04:30) |
| Followed items, reports and keys: until removed by the user or the account is deleted (11) | `ON DELETE CASCADE` in V12, V13 and V14 |
| 12 months of inactivity, notice 30 days before deletion (11) | `CleanUpAccountsUsecase.INACTIVITY`, `DEADLINE_AFTER_NOTICE` |
| Immediate deletion on request; sending logs unlinked (11) | `ConfirmAccountDeletionUsecase`; `ON DELETE CASCADE` and `ON DELETE SET NULL` (V9) |
| Encrypted backups, up to 14 days (11, 12) | `implantacao/README.md`, section 7 (`find -mtime +14`; `rclone crypt` on R2, `--min-age 14d`) |
| Passwords, sessions, codes and API keys stored only as hashes; leaked-password check without sending the password; attempt limits (12) | `Argon2PasswordHash`, `VerificationCode`, `GeneratedApiKey`, `PwnedPasswordsClient` (k-anonymity), `AccountLimits`, `SignInUsecase` |
| Export, correction and deletion in Minha conta (My account) (13) | `/conta/dados`, `/conta/perfil`; `ExportAccountDataUsecase` and `InternalAccountController.export` (includes alerts, reports and keys) |
| New acceptance when the version changes (14) | `PrivacyPolicy`, `UpdateProfileUsecase`, `incompleteAccount` in the frontend |

## 5. Points for the legal review

1. Consent as the legal basis combined with a mandatory profile to have an account (art. 9º, § 3º): assess whether
   performance of a contract or legitimate interest would be more appropriate for some of the data.
2. Classification of the controller (a natural person) as a small-scale processing agent and the DPO exemption.
3. The statement that art. 15 of the Marco Civil does not apply.
4. Handling of the CPF of suppliers who are natural persons shown on the site (the downloadable dataset already masks it).
5. Limitation of liability clauses in light of the CDC, including regarding text generated by language
   models and charges from the AI provider.
6. Classification of the AI reports feature: the statement that NexoPúblico is neither controller nor
   processor of the call the user's browser makes to Anthropic with the user's own key.

## 6. Legal open items

Tracked in `docs/pendencias.md`:
- legal review of both documents before enabling accounts in production;
- confirm that the data processing agreements (DPAs) of Brevo and Cloudflare (Hostear is in Brazil: no international transfer) incorporate the standard
  clauses of Res. CD/ANPD 19/2024, or sign them; until then, clause 9 of the Policy does not match the facts;
- keep the simplified record of processing operations (Res. CD/ANPD 2/2022).
