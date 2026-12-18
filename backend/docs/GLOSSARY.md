# NexoPúblico glossary

Maps the Portuguese terms of the Chamber of Deputies and of the site to the English names used in the code (backend
and frontend). Every name in the "Code" column exists in the code today.

## Naming rules

- One English name per concept: `Deputy` (never "Representative"), `Supplier` (never "Vendor"), `VotingEvent` for a
  voting record (never "VotingSession").
- Public contracts keep their Portuguese names through explicit mappings: URLs, query and form parameters
  (`@BindParam` + `@Parameter`), JSON keys (`@JsonProperty`), database schemas, tables and columns, environment
  variables and cookies. The Chamber's raw DTOs in `infrastructure/chamber` keep the source's names.
- Source values stay as published: party acronyms, vote options (`Sim`, `Não`, `Abstenção`, `Obstrução`,
  `Artigo 17`), guidance issuers (`Governo`, `Maioria`) and caucus labels (`Fdr ...`, `Bl ...`).
- Persisted enum values keep their Portuguese codes through `CodedEnum` (for example `FollowTargetType.DEPUTY` is
  stored as `DEPUTADO`). `VerificationPurpose` keeps Portuguese symbols because `name()` is part of the HMAC input of
  stored codes ([`VerificationCode.hash`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/VerificationCode.java)):
  renaming a symbol would invalidate every pending code.
- Applied Flyway migrations are immutable, so their file names and comments stay in Portuguese. The schemas are
  `controle`, `core`, `leitura` and `conta`.
- Units: amounts are integer BRL cents; a percentage is on a 0–100 scale (`Percentage.from` rounds to one decimal and
  returns null when the total is not positive); a fraction is on a 0–1 scale.

## Legislative domain

| Portuguese | Code | Notes |
|---|---|---|
| deputado | `Deputy`, `DeputySummary`, `deputyId` | A member of Brazil's Chamber of Deputies. |
| legislatura | `LegislativeTerm`, `term` | A numbered four-year term with start and end dates. Not a deputy's mandate. |
| mandato | `Mandate` | One segment of a deputy's history within a term (party, state, situation); a term can hold several. |
| partido | `Party`, `partyId`, `partyAcronym` | Official names and acronyms are data. |
| sigla | `acronym` | Published short identifier of a party or body. |
| bancada | `caucus` | Source label that issues voting guidance: a party, a federation (`Fdr ...`), a bloc (`Bl ...`) or a leadership. [`CaucusResolution.partyCaucus`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/CaucusResolution.java) finds the one that speaks for a party; leaderships (`Governo`, `Maioria`, `Minoria`, `Oposição`) never do. |
| frente parlamentar | `ParliamentaryFront` | Cross-party membership group; not a caucus. |
| órgão | `LegislativeBody` | Any Chamber body. Committees appear as `committees` / `currentCommittees`. |
| Plenário | `plenary` | Flag on `RollCallVote`. Attendance, party loyalty and government alignment count Plenary votes only. Source acronym `PLEN`. |
| proposição | `LegislativeProposal`, `CompleteProposal` | Any proposal handled by the Chamber, not only bills. |
| autoria | `Authorship` | Link between a proposal and its authors. |
| relatoria | `rapporteurships`, `rapporteur` | Responsibility for reporting on a proposal; distinct from authorship. |
| tramitação | `ProcessingStep` | One step in a proposal's processing history. |
| tema | `Topic` | Official topic of a proposal. As a follow target it is `FollowTargetType.THEME` (code `TEMA`). |
| evento | `LegislativeEvent`, `eventId` | A meeting or session of a body. A voting event may point to one (JSON `eventoId`). |
| presença | `votingAttendance`, `meetingAttendance` | Attendance in votes and in events are different metrics. |
| UF | `stateCode` | Two-letter state code; JSON key `uf`. |

## Voting

| Portuguese | Code | Notes |
|---|---|---|
| votação | `VotingEvent`, `votingEventId` | One voting record with its description, outcome and counts; not a whole sitting. Public Chamber voting IDs (strings) and internal integer IDs are not interchangeable. |
| votação nominal | `nominal` | A voting event that records individual votes. Not every voting event is nominal. |
| voto nominal | `RollCallVote`, `option` | A deputy's recorded vote; `option` holds the source value (`Sim`, `Não`, ...). |
| orientação de bancada | `CaucusVotingGuidance`, `VotingGuidance` | Guidance recorded for a caucus label; it does not mean every member followed it. |
| resultado | `VotingOutcome` | `APPROVED`, `REJECTED`, `TEXT_KEPT`, `TEXT_REMOVED`; null when unknown, never forced to a boolean. |
| placar | `VoteTally`, `PartyVoteTally` | Counts of yes, no, abstention and obstruction. |
| fidelidade partidária | `partyLoyalty` | Agreement with the party's resolved yes/no guidance, Plenary only ([`VotingBehaviorCalculation`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/VotingBehaviorCalculation.java)). |
| alinhamento com o governo | `governmentAlignment` | Agreement with the `Governo` yes/no guidance, Plenary only. |
| comportamento nas votações | `VotingBehavior` | Raw counts behind loyalty, alignment and party tallies. |
| coesão | `VotingCohesion.rice` | Rice index; abstentions and obstruction excluded; null without yes/no votes. |
| concordância | `AgreementMatrix` | Share of common votes in which two deputies voted the same way. |
| proximidade | `ProximityMap` | Voting-proximity map of deputies; it measures voting similarity, not ideology. |

## Expenses and statistics

| Portuguese | Code | Notes |
|---|---|---|
| despesa | `Expense` | One entry of the parliamentary expense allowance (CEAP, not salary). Negative amounts are reversals (estornos). |
| lançamento da cota | `AllowanceEntry` | Normalized input record before persistence, with references still to resolve. |
| gasto | `Spending`, `CategorySpending` | Aggregated spending; an individual record is an `Expense`. |
| categoria de despesa | `category`, `expenseKindId`, `CategoryStatistics` | Expense type used for filters and per-category statistics. |
| fornecedor | `Supplier`, `cnpjCpf` | Recipient of an expense; `cnpjCpf` keeps the source's combined company/person tax ID. |
| valor do documento / glosa / valor líquido | `documentAmount`, `disallowedAmount`, `netAmount` | Amounts in cents. A glosa is an amount the Chamber disallowed, not a tax deduction. |
| acima do padrão | `SpendingAssessment.aboveNormal`, `AssessedExpense` | Robust z-score above 3.5, or above the 90th percentile and the median when the MAD is zero ([`SpendingAssessment`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/SpendingAssessment.java)). Not evidence of wrongdoing. |
| valores atípicos | `OutlierDetection` | Unusual values within a comparison group. |
| sobreposição | `Overlap`, `SortedIdSets.intersectionSize`, `SortedIdSets.jaccard` | Shared membership between parliamentary fronts; count and ratio are different fields. |
| gargalo | `Bottleneck` | Proposal-processing analysis. |
| percentual / fração | `Percentage`, `fraction`, `fractionBelow` | 0–100 versus 0–1; never mixed silently. |
| mediana, MAD, percentil | `Statistics.median`, `Statistics.mad`, `Statistics.percentile` | Backend, on sorted integer cents. |
| quantil, largura de Silverman, densidade | `quantile`, `silvermanBandwidth`, `kernelDensityEstimate` | Frontend `app/lib/statistics.ts`: type-7 quantile, robust Silverman bandwidth, Gaussian KDE. Not a fitted normal curve. |

## Data loading, queries and export

| Portuguese | Code | Notes |
|---|---|---|
| carga | `DataLoad`, `NewDataLoad`, `DataLoadPort` | A recorded loading run (schema `controle`); not HTTP load. |
| fonte da carga | `LoadSource` | `ANNUAL_FILE`, `API`, `ON_DEMAND` (codes `ARQUIVO_ANUAL`, `API`, `SOB_DEMANDA`). |
| sincronização | `SynchronizationService` | Orchestrates loads under a single lock. |
| importação | `FileImportPort`, `ImportResult` | Parsing and persistence of a file within a load. |
| arquivo bruto | `rawFile` | The unmodified source file, kept outside the database. |
| fila | `DataLoadQueue`, `OnDemandQueuePort` | Serialized processing of queued loads. |
| cobertura | `DataCoverage` | Terms and years the database should have and does not; feeds the automatic repair. |
| recurso | `resource` | Stable codes such as `despesas` and `votacoes_votos`. |
| cadastros (dados) | `ReferenceDataPort` | Chamber registries (deputies, parties, bodies, fronts); not user sign-up. |
| estado da fonte | `SourceStatus`, `SourceCheck` | Health and freshness of the Chamber's API and files, not of a load. |
| consulta / busca | `*Queries`, `search` | Read models; `search` is the user's free-text filter. |
| paginação | `Page`, `Pagination` | Public parameters `pagina` and `itens`. |
| resumo | `Summary` | Precomputed or compact aggregate. |
| conjunto de exportação | `ExportDataset`, `ExportField` | Dataset definition; its code fixes URLs, file names and dictionary keys. |
| exportação publicada | `DatasetExport` | A downloadable file with year, row count, size, hash and source load IDs. |

## Accounts and site

| Portuguese | Code | Notes |
|---|---|---|
| conta | `AccountsService` | Account features; schema `conta`. |
| usuário | `User`, `UserProfile` | The account holder. |
| cadastro (conta) | `Registration`, `PendingRegistrationPort` | Sign-up request; it stays pending until the emailed code is confirmed. |
| sessão | `UserSession` | Signed-in session; the token is in the `__Host-nexo_sessao` cookie (`HttpOnly`: page scripts cannot read it) and the site's server forwards it to the backend. |
| código de verificação | `VerificationCode`, `VerificationPurpose` | Six-digit code; purposes `CADASTRO`, `RECUPERACAO`, `TROCA_EMAIL`, `EXCLUSAO`. |
| recuperação de senha | `StartPasswordRecoveryUsecase`, `ConfirmPasswordRecoveryUsecase` | |
| troca de e-mail / exclusão de conta | `EmailChange`, `AccountDeletion` | Each with its own verification purpose. |
| chave de API | `ApiKey`, `GeneratedApiKey` | Personal credential for the public API. |
| seguimento | `Follow`, `FollowTargetType` | A followed deputy, proposal, topic or the Plenary; news appear on `/conta/seguindo`. Not "subscription", which suggests a paid plan. |
| perfil de uso | `UsageProfile` | Self-declared usage category, not an authorization role. |
| uso de recursos | `AccountFeatureUsage` | Aggregate counts per feature, not an audit trail. |
| visita | `Visits`, `VisitPort`, `VisitOrigin` | Privacy-conscious page-view counting. |
| painel | `app/lib/panel.server.ts`, `app/routes/panel/` | The admin's isolated `/painel` for data loads; not the user's account area. |

## Former names

The history before the translation uses Portuguese names. The main patterns:

| Former | Current |
|---|---|
| `<Conceito>Porta` (`DeputadoPorta`) | `<Concept>Port` (`DeputyPort`) |
| `executar`, `buscar`, `listar`, `calcular`, `obter` | `execute`, `find`, `list`, `calculate`, `get` |
| `Filtro`, `Pagina` | `Filter`, `Page` |
| `Conjuntos.intersecao`, `Conjuntos.jaccard` | `SortedIdSets.intersectionSize`, `SortedIdSets.jaccard` |
| frontend `lib/estatistica.ts` (`quantil`, `fracaoAbaixo`, `larguraSilverman`, `densidade`) | `lib/statistics.ts` (`quantile`, `fractionBelow`, `silvermanBandwidth`, `kernelDensityEstimate`) |

Use cases keep the `Usecase` suffix (`FindDeputyProfileUsecase`). When a new feature brings a concept that is not
here, add it with the name the code uses.
