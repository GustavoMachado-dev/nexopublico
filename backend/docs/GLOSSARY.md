# NexoPúblico glossary

Revision: 2026-11-16 · Scope: internal English identifiers.

This glossary is the canonical vocabulary for the code's English names. The internal-code migration is complete on
both repositories: Java and TypeScript types, packages, files, methods, fields, variables, component props, internal
object keys, comments and log messages use the names below. External contracts keep their Portuguese names through
explicit mappings (`@JsonProperty`, `@BindParam` + `@Parameter`, `@Name`, `@Column`, named `@RequestParam`/
`@PathVariable`), and the Chamber's raw DTOs keep the source's names. Definitions follow the current source model
and rules; they are not a replacement for the Chamber's official vocabulary or a legal classification.

## Naming and compatibility policy

- Use one canonical English name for each concept. Java types use PascalCase;
  methods, fields and TypeScript functions use camelCase. Preserve established
  framework suffixes and the `br.dev.gfmachado.nexopublico` namespace.
- Translate internal identifiers, comments and technical documentation. Do not
  translate NexoPúblico, Chamber entity names, party acronyms, proposal titles or
  other official data values merely because an identifier changes.
- Preserve the Chamber's raw DTO names and property names in Portuguese. Keep
  conversion to the internal model explicit at the integration boundary.
- Preserve our existing HTTP paths, query/form parameters, JSON property names
  and values, physical database names, resource codes, environment variables,
  cookies, headers and script interfaces. English internal names require explicit
  mappings wherever a framework currently derives these contracts from symbols.
- A frontend transport type may have an English type name and Portuguese JSON
  keys. A cast such as `as T` is not a runtime mapping or contract validation.
- Keep applied migrations unchanged, including filenames and comments. Preserve
  stored enum values through explicit conversions before renaming enum symbols.
- Preserve cryptographic inputs as well as stored data: verification purposes are
  included via `VerificationPurpose.name()` in HMAC input. A database
  converter alone would not preserve pending verification codes after an enum
  rename. Keep the original purpose code in that input.
- Keep the UI in PT-BR during the internal-code milestone. English presentation
  is a separate milestone; translating official input values inside calculation
  rules would change behavior and is outside an identifier rename.

## Legislative domain

| Portuguese concept | Canonical internal English | Definition and usage |
|---|---|---|
| deputado | `Deputy` | A member of Brazil's Chamber of Deputies. Explain that phrase on first mention in public prose. Do not alternate identifiers with `Representative`. |
| resumo de deputado | `DeputySummary` | Compact deputy model; a summary is not a separate political entity. |
| legislatura | `LegislativeTerm` | Identified legislative period with start/end dates, as in `Legislatura`. It is neither a single meeting nor a deputy's individual mandate. |
| mandato | `Mandate` | A deputy's mandate/history segment in the application. Do not replace it with `LegislativeTerm`: several segments can belong to one term. |
| partido | `Party` | Political party. Preserve official names and acronyms as data. |
| sigla | `acronym` | The published short identifier of a party or body. Use `partyAcronym` or `bodyAcronym` when the owner is otherwise ambiguous. |
| bancada | `Caucus` | Parliamentary grouping used to resolve voting guidance. Source labels may represent parties, federations, blocs or leaderships; preserve those strings. |
| tamanho da bancada | `caucusSize` | Number of members of a caucus. `Caucus` itself does not mean its size. |
| federação | `PartyFederation` | A grouping distinct from an individual party; source abbreviations such as `Fdr` remain data. |
| bloco | `ParliamentaryBloc` | Parliamentary grouping represented by source labels such as `Bl ...`; do not conflate it with a party or parliamentary front. |
| liderança | `Leadership` | Source guidance issuer such as `Governo`, `Maioria`, `Minoria` or `Oposição`. `CaucusResolution` explicitly excludes these when resolving a party's caucus. |
| frente parlamentar | `ParliamentaryFront` | The membership grouping represented by the application's front resources. Keep it separate from party caucuses. |
| órgão | `LegislativeBody` | General Chamber body. Use `Committee` only for a subtype that is actually a committee. |
| comissão | `Committee` | A specific type of legislative body, not a translation for all bodies. |
| Plenário | `Plenary` | The plenary context used by attendance, loyalty and alignment rules. The source acronym `PLEN` stays unchanged. |
| proposição | `LegislativeProposal` | General proposal handled by the Chamber. Use `Bill` only for a subtype that is a bill, not for the whole proposal model. |
| autoria | `Authorship` | Association between a proposal and its authors. An author is not necessarily the proposal's rapporteur. |
| relatoria | `RapporteurAssignment` | Assignment of responsibility for reporting on a proposal. |
| tramitação | `ProcessingStep` | An individual proposal-processing record. Use `ProposalProgress` for the aggregate progression of a proposal, not as an interchangeable name for a single step. |
| tema | `Topic` | Classification used in search and follow targets. Keep official topic labels as data. |
| evento | `LegislativeEvent` | An event referenced by agenda, body or attendance data. It is separate from the voting procedure and can be linked through `eventoId`. |
| presença | `Attendance` | Participation count/indicator for the context explicitly specified by the rule: events and voting attendance must remain distinct. |
| UF | `State` | Brazilian federative-unit concept used by the application. Preserve two-letter values, the JSON key `uf` and existing filter parameters. |

## Voting: procedure, meeting and individual choice

| Portuguese concept | Canonical internal English | Definition and usage |
|---|---|---|
| votação | `VotingEvent` | One Chamber voting record/procedure, with its own ID, description, outcome and possible counts. It may be roll-call or non-roll-call. It is not an entire plenary sitting. |
| sessão legislativa/reunião | `LegislativeSession` | Reserved for an actual session/meeting concept if represented by a future or existing specific model. Do not rename a `votacao` record to `VotingSession` or `LegislativeSession`. |
| votação nominal | `rollCall` | A property of a voting event that records individual choices. Suggested field: `rollCall`; not every `VotingEvent` is a roll-call event. |
| voto | `Vote` | An individual choice or a count of individual choices, with the containing context making the owner clear. |
| voto nominal | `RollCallVote` | A deputy's individual recorded vote within a voting event; the existing `RollCallVote` model. Do not use this name for the entire voting event. |
| opção do voto | `choice` | Source choice such as `Sim`, `Não`, `Abstenção`, `Obstrução` or `Artigo 17`. Keep these values intact in rules and transport during migration. |
| orientação de bancada | `CaucusVotingGuidance` | Recommendation recorded for a source grouping in a voting event. The name does not imply every deputy followed it. |
| resolução da bancada | `CaucusResolution` | The rule that identifies which party/federation/bloc label supplies a party's guidance. It does not resolve a vote outcome. |
| resultado de votação | `VotingOutcome` | Approval/rejection or text-maintained/text-removed outcome inferred by the existing rule. Unknown remains unknown; do not force a boolean. |
| placar | `VoteTally` | Counts of choices, such as yes/no/abstention/obstruction, for a voting event or party. |
| placar por partido | `PartyVoteTally` | A tally for a party in a voting event, optionally including its guidance. |
| fidelidade partidária | `PartyLoyalty` | Agreement with the party's resolved yes/no guidance under the current plenary-only rule. Preserve its denominator and exclusions. |
| alinhamento com o governo | `GovernmentAlignment` | Agreement with `Governo` yes/no guidance under the existing plenary-only rule. `Governo` is a source lookup key, not an identifier to translate. |
| coesão | `VotingCohesion` | The rule measuring how united a group voted. The current Rice implementation excludes abstentions/obstruction and returns null without yes/no votes. |
| comportamento nas votações | `VotingBehavior` | Combined counts used to compute loyalty, alignment and party tallies. Keep counts separate from derived percentages. |

The distinction follows
[`VotingEventQueries`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/query/VotingEventQueries.java),
[`RollCallVote`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/RollCallVote.java)
and [`VotingBehaviorCalculation`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/VotingBehaviorCalculation.java).
Public Chamber voting IDs and internal integer IDs are not interchangeable;
renaming `votacaoId` must preserve whichever identifier the specific model uses.

## Expenses, analysis and numerical meaning

| Portuguese concept | Canonical internal English | Definition and usage |
|---|---|---|
| despesa | `Expense` | An individual allowance-expense record. Existing domain amounts are integer BRL cents; negative amounts represent reversals. |
| gasto | `Spending` | Aggregate spending or a spending metric. Use `Expense` for an individual expense record instead. |
| lançamento da cota | `AllowanceEntry` | Normalized input record ready for persistence, with Chamber IDs and references still to resolve. |
| cota parlamentar | `ParliamentaryExpenseAllowance` | The CEAP allowance. Preserve `CEAP` and explain the official name in public prose. It is not a deputy's salary. |
| categoria de despesa | `ExpenseCategory` | Category used for filtering and category-specific statistics. |
| fornecedor | `Supplier` | Recipient/supplier associated with an expense. Do not alternate identifiers with `Vendor`. |
| CNPJ/CPF | `taxId` | Digit-normalized identifier where the model combines CNPJ/CPF. Preserve source values and transport/column names; do not infer entity type solely from this rename. |
| valor do documento | `documentAmount` | Original documented amount in the model's existing units. |
| glosa | `disallowedAmount` | Amount disallowed in the recorded allowance expense. It is not a tax deduction. |
| valor líquido | `netAmount` | Net recorded amount in cents in the existing expense model. |
| estorno | `Reversal` | Negative expense entry. Preserve existing inclusion/exclusion rules. |
| avaliação do gasto | `SpendingAssessment` | The existing robust category-based unusual-spending rule. It does not establish fraud or illegality. |
| acima do padrão | `aboveCategoryBaseline` | The boolean determined by the rule's robust z-score or zero-MAD fallback. Do not replace its exact meaning with a subjective label. |
| sobreposição | `Overlap` | Shared membership between sets, especially parliamentary fronts. Distinguish count from ratio. |
| proximidade | `Proximity` | Similarity/positioning concept used in voting analysis. Preserve the actual metric rather than infer ideological agreement. |
| concordância | `Agreement` | Fraction or percentage of comparable choices that match, according to the existing rule. |
| gargalo | `Bottleneck` | The proposal-processing analysis as currently implemented; preserve its population and thresholds. |
| percentual | `Percentage` | Value on a 0–100 scale. `Percentage.from` rounds to one decimal and returns null for nonpositive denominators. |
| fração | `fraction` | Value on a 0–1 scale. Do not silently convert it to percentage units. |
| quantil | `quantile` | Existing FE type-7 interpolation over sorted observations, with `p` on a 0–1 scale. |
| percentil | `percentile` | Quantile expressed with a 0–100 percentile parameter where the existing rule uses that scale. |
| mediana | `median` | Existing median calculation; integer-cent and floating-point implementations may have different rounding rules. |
| desvio absoluto mediano | `medianAbsoluteDeviation` | MAD used by the robust expense rule; preserve normalization constants. |
| largura de banda de Silverman | `silvermanBandwidth` | Existing robust Silverman bandwidth function, including its fallbacks. |
| densidade estimada por núcleo | `kernelDensityEstimate` | Existing FE Gaussian KDE with reflected boundaries. Do not describe it as a fitted normal distribution. |

See [`Expense`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/Expense.java),
[`SpendingAssessment`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/SpendingAssessment.java)
and [`VotingCohesion`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/VotingCohesion.java).
Translation must preserve BRL, cents, null/NaN handling, precision, rounding,
ordering, denominators, and the direction of comparisons.

## Synchronization, query and export

| Portuguese concept | Canonical internal English | Definition and usage |
|---|---|---|
| carga | `DataLoad` | An orchestrated data-loading run with status, lineage and recorded metadata. It is not HTTP request load. |
| nova carga | `NewDataLoad` | Input used to open a loading-run record. |
| fonte da carga | `LoadSource` | Origin mode such as annual file, API or on-demand load. Existing persisted codes remain PT. |
| sincronização | `Synchronization` | Process that obtains and updates source data through the existing ingestion flow. |
| importação | `Import` | The parsing/persistence stage within loading; do not collapse orchestration and file import into the same type. |
| recurso | `resource` | Identified source/application resource. Existing strings such as `despesas` and `votacoes_votos` are stable codes. |
| bruto | `raw` | Unmodified source data/file. Use `rawFile` for a file and retain DTO/raw source fields in PT. |
| fila | `Queue` | Existing serialized or deferred processing queue. Preserve scheduling and concurrency behavior. |
| referência | `reference` | Context-specific reference year/period or lookup item. Prefer `referenceYear` when it is specifically a year. |
| consulta | `Query` | Read-oriented operation/model. Use `Search` for user text search, not as a synonym for every database query. |
| paginação | `Pagination` | Existing page-based list navigation. Preserve public `pagina`/`itens` parameters and maximum sizes. |
| deslocamento | `offset` | Number of rows skipped, as computed by the current pagination model. |
| resumo | `Summary` | Precomputed or compact aggregate/read model; preserve whether it is precomputed or derived. |
| conjunto de exportação | `ExportDataset` | Dataset definition whose stable code determines URLs, filenames and SQL/dictionary resource names. |
| exportação (arquivo publicado) | `DatasetExport` | A published downloadable artifact with year, row count, size, hash and source load IDs. |
| campo de exportação | `ExportField` | A field in the dataset dictionary. Published column names and dictionary keys stay compatible. |
| cadastro básico (dados) | `ReferenceData` | Source registries used to resolve entities. This is separate from user registration. |
| estado da fonte | `SourceStatus` | Health/freshness observations of the upstream API/files, not the status of an individual load. |

See [`NewDataLoad`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/NewDataLoad.java),
[`ExportDataset`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/ExportDataset.java)
and [`DatasetExport`](../src/main/java/br/dev/gfmachado/nexopublico/core/model/DatasetExport.java).
The `controle`, `core`, `leitura` and `conta` schema names remain unchanged.

## Accounts, security and browser state

| Portuguese concept | Canonical internal English | Definition and usage |
|---|---|---|
| conta | `Account` | User-facing account feature boundary; the existing physical schema remains `conta`. |
| usuário | `User` | The account-holder model. Do not expose session secrets as user data. |
| cadastro (conta) | `Registration` | Account signup, distinct from reference-data loading. |
| cadastro pendente | `PendingRegistration` | Registration awaiting confirmation; preserve existing expiration and verification behavior. |
| sessão do usuário | `UserSession` | Authentication session, distinct from a legislative meeting. |
| finalidade do código | `VerificationPurpose` | Purpose discriminator bound into verification HMAC and stored-code lookup. Preserve its existing PT code for both uses. |
| código de verificação | `VerificationCode` | Six-digit account verification code, distinct from a session token or API key. |
| recuperação | `PasswordRecovery` | Account recovery context represented by `RECUPERACAO`; keep the code stable. |
| troca de e-mail | `EmailChange` | Verified change of email address; preserve purpose separation from registration/recovery. |
| exclusão de conta | `AccountDeletion` | Account-removal flow and verification purpose. |
| chave de API | `ApiKey` | Product API credential. It is not the user's browser-only AI-provider key. |
| chave do provedor de IA | `providerApiKey` | Credential entered by the user for direct browser-to-provider requests. It must not be sent to our backend or logs. |
| seguimento | `Follow` | Account follows a deputy, proposal, topic or plenary target to receive alerts. Avoid `Subscription`, which could suggest a paid plan. |
| tipo de seguimento | `FollowTargetType` | Stable target-category concept; persisted `DEPUTADO`, `PROPOSICAO`, `TEMA`, `PLENARIO` remain unchanged. |
| frequência de alertas | `AlertFrequency` | Existing daily/weekly/none configuration; stored codes `DIARIA`, `SEMANAL`, `NENHUMA` remain unchanged. |
| perfil de uso | `UsageProfile` | User-declared usage category, not an authorization role. Preserve stored category codes. |
| relatório | `Report` | Saved report output in account features; preserve legal/prompt version semantics. |
| ação de conta (métrica) | `AccountFeatureUsage` | Aggregate feature-use category in `AccountFeatureUsage`, not an audit trail of individual actions. |
| descadastro de alertas | `Unsubscribe` | Alert opt-out mechanism, distinct from deleting an account. |
| painel | `AdminPanel` | Existing isolated administrative interface, not the user's account dashboard. |
| visita | `Visit` | Existing privacy-conscious traffic measurement concept. Keep browser storage and published privacy behavior unchanged. |

The browser receives a session cookie marked HttpOnly; client JavaScript cannot
read its token. SSR forwards that token to the backend. Do not claim that the
token never reaches the browser. Existing cookie/storage names stay unchanged
unless a separately reviewed compatibility strategy explicitly handles old state.

For verification-purpose compatibility, inspect
[`VerificationCode.hash`](../src/main/java/br/dev/gfmachado/nexopublico/core/rule/VerificationCode.java)
before changing enum symbols, not only persistence adapters.

## Conventions for internal names

The left column is the Portuguese pattern used before the migration; keep it in mind when reading old commits.

| Former pattern | Canonical pattern | Example |
|---|---|---|
| `<Conceito>Porta` | `<Concept>Port` | `DeputadoPorta` → `DeputyPort` |
| `<Verbo><Objeto>Usecase` | `<Verb><Object>Usecase` | Keep the existing `Usecase` suffix casing to avoid an unrelated convention rewrite. |
| `executar` | `execute` | Use-case operation only; not a blanket replacement of domain verbs. |
| `buscar` | `find` | Retrieve a specific object/result. Preserve missing-result semantics. |
| `listar` | `list` | Retrieve a list or page. |
| `calcular` | `calculate` | Perform a calculation; preserve pure/core boundaries. |
| `obter` (HTTP client helper) | `get` | Internal helper name only; existing URLs and methods remain unchanged. |
| `<Conceito>Request/Response/DTO` | `<Concept>Request/Response/DTO` | Preserve layer-specific types, explicit mapping and published JSON keys. |
| `Filtro` | `Filter` | Preserve request parameter names even if model fields become English. |
| `Pagina` | `Page` | Keep pagination behavior and serialized property names. |

## Pilot vocabulary (applied)

These names were chosen from pure code and tests before the full migration and are now in the code.

| Former symbol/module | Current name | Reason |
|---|---|---|
| `core/rule/Conjuntos.java` | `SortedIdSets.java` | Its methods operate on sorted arrays of IDs, not arbitrary Java sets. |
| `Conjuntos.intersecao` | `SortedIdSets.intersectionSize` | Returns a count, not an intersection collection. |
| `Conjuntos.jaccard` | `SortedIdSets.jaccard` | Established metric name; preserve empty-union behavior. |
| FE `app/lib/estatistica.ts` | `app/lib/statistics.ts` | Pure descriptive-statistics helpers. |
| `quantil` | `quantile` | Preserve type-7 interpolation and NaN behavior. |
| `fracaoAbaixo` | `fractionBelow` | Strictly less than the threshold; returns a fraction, not a percentage. |
| `larguraSilverman` | `silvermanBandwidth` | Preserve robust estimator and fallback behavior. |
| `densidade` | `kernelDensityEstimate` | Names the actual KDE calculation rather than an arbitrary density function. |

The backend test is `core/rule/AnalysisRulesTest.java`; its production consumer is
`CalculateFrontOverlapUsecase.java`. Frontend coverage is in `app/lib/statistics.test.ts`, with consumers in
`components/comparison.tsx` and `routes/compare.tsx`.

## Decisions and extensions

The provisional planning term `VotingSession` is superseded here by
`VotingEvent`, based on the source distinction between a voting record and its
optional `eventoId`. The coordinator accepted this correction during O0.

Before adding a new feature, extend this glossary for concepts not represented above, using the existing code's
semantics. When a source label, stored value or
HTTP field appears to conflict with the English term, preserve the external
value and document its mapping; do not silently change the contract.
