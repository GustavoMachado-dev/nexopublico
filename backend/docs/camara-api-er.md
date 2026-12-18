# Chamber Open Data API — entity-relationship model

Map of how API v2 (`https://dadosabertos.camara.leg.br/api/v2`) organizes its data, built from
the 79 endpoints, the `infrastructure/chamber/dto/*Raw.java` DTOs (which mirror the real JSON) and calls
to the API on 2026-10-09.

Entity and attribute names are **the API's**, with no translation or normalization. Sections 1 to 8 describe the
API; [section 9](#9-how-the-database-stores-it) shows what the database keeps and how it resolves the findings.

Diagram conventions:

- `PK` = the entity's own identifier in the API; `FK` = reference to another entity.
- The comment on each FK says **how** the API expresses the link: `id`, `uri` (the id has to be extracted from the
  end of the URL) or `sigla` (acronym, no id — a weak link, see [Findings](#findings-that-matter-for-modeling)).
- Entities with an uppercase name and no endpoint of their own (e.g. `GABINETE`, `FORNECEDOR`) are
  embedded in another entity's JSON.
- An entity that appears without attributes in one diagram is detailed in another.

---

## 1. Overview

Only the entities that have their own endpoint (`/resource/{id}`) and the links between them.

```mermaid
erDiagram
    LEGISLATURA ||--o{ DEPUTADO      : "mandates (historico)"
    LEGISLATURA ||--o{ BLOCO         : "in force in"
    LEGISLATURA ||--o{ FRENTE        : "created in"
    LEGISLATURA ||--o{ GRUPO         : "status per term"
    LEGISLATURA ||--o{ DEPUTADO      : "mesa diretora (board)"
    LEGISLATURA ||--o{ DEPUTADO      : "leaderships"

    PARTIDO     |o--o{ DEPUTADO      : "affiliation (sigla)"
    BLOCO       }o--o{ PARTIDO       : "made up of"
    PARTIDO     |o--o{ DEPUTADO      : "leader / vice-leader"

    FRENTE      }o--o{ DEPUTADO      : "members"
    GRUPO       }o--o{ DEPUTADO      : "members"
    ORGAO       }o--o{ DEPUTADO      : "members"

    ORGAO       }o--o{ EVENTO        : "holds"
    EVENTO      }o--o{ DEPUTADO      : "attendance"
    EVENTO      }o--o{ PROPOSICAO    : "agenda (pauta)"
    EVENTO      |o--o{ VOTACAO       : "takes place in"
    ORGAO       ||--o{ VOTACAO       : "votes"

    PROPOSICAO  }o--o{ DEPUTADO      : "authorship"
    PROPOSICAO  }o--o{ ORGAO         : "authorship / proceedings"
    PROPOSICAO  }o--o{ PROPOSICAO    : "related"
    PROPOSICAO  |o--o{ VOTACAO       : "subject"
    VOTACAO     }o--o{ PROPOSICAO    : "affected"
    VOTACAO     }o--o{ DEPUTADO      : "votes"
    VOTACAO     }o--o{ PARTIDO       : "guidance"
```

| Entity | Source endpoints | Key in the API |
|---|---|---|
| LEGISLATURA | `/legislaturas`, `/legislaturas/{id}` | `id` int (e.g. 57) |
| DEPUTADO | `/deputados`, `/deputados/{id}`, + summary in ~10 other endpoints | `id` long |
| PARTIDO | `/partidos`, `/partidos/{id}` | `id` long |
| BLOCO | `/blocos`, `/blocos/{id}` | `id` **string** (e.g. "584") |
| FRENTE | `/frentes`, `/frentes/{id}`, `/deputados/{id}/frentes` | `id` long |
| GRUPO | `/grupos`, `/grupos/{id}` | `id` long |
| ORGAO | `/orgaos`, `/orgaos/{id}`, + summary in events | `id` long |
| EVENTO | `/eventos`, `/eventos/{id}`, `/deputados/{id}/eventos`, `/orgaos/{id}/eventos` | `id` long |
| PROPOSICAO | `/proposicoes`, `/proposicoes/{id}`, + summary in agendas and voting events | `id` long |
| VOTACAO | `/votacoes`, `/votacoes/{id}`, `/proposicoes/{id}/votacoes`, `/orgaos/{id}/votacoes`, `/eventos/{id}/votacoes` | `id` **string** `"{idProposicao}-{seq}"` (e.g. "2313792-92") |

---

## 2. Deputies

`/deputados/{id}` returns the personal data (stable); the deputy's "situation" in each legislative term
(party, state (UF), electoral name, office) comes in `ultimoStatus` and, over time, in
`/deputados/{id}/historico`.

```mermaid
erDiagram
    DEPUTADO ||--o{ DEPUTADO_STATUS : "historico (ultimoStatus = most recent)"
    LEGISLATURA ||--o{ DEPUTADO_STATUS : "idLegislatura"
    PARTIDO |o--o{ DEPUTADO_STATUS : "siglaPartido / uriPartido"
    DEPUTADO_STATUS ||--o| GABINETE : "only in ultimoStatus"
    DEPUTADO ||--o{ DESPESA : "/deputados/{id}/despesas"
    FORNECEDOR ||--o{ DESPESA : "cnpjCpfFornecedor"
    DEPUTADO ||--o{ DISCURSO : "/deputados/{id}/discursos"
    EVENTO |o--o{ DISCURSO : "uriEvento"
    DEPUTADO ||--o{ MANDATO_EXTERNO : "/deputados/{id}/mandatosExternos"
    PARTIDO |o--o{ MANDATO_EXTERNO : "uriPartidoEleicao"
    DEPUTADO ||--o{ OCUPACAO : "/deputados/{id}/ocupacoes"
    DEPUTADO ||--o{ PROFISSAO : "/deputados/{id}/profissoes"

    DEPUTADO {
        long id PK
        string uri
        string nomeCivil
        string cpf
        string sexo
        date dataNascimento
        date dataFalecimento "null if alive"
        string ufNascimento
        string municipioNascimento
        string escolaridade
        string urlWebsite
        string redeSocial "list of URLs"
    }
    DEPUTADO_STATUS {
        long id FK "deputy id"
        int idLegislatura FK "id"
        string nome "parliamentary name"
        string nomeEleitoral
        string siglaPartido FK "sigla; uriPartido is usually null in ultimoStatus"
        string siglaUf
        string situacao "e.g. Exercicio, Licenca"
        string condicaoEleitoral "Titular, Suplente"
        string descricaoStatus
        datetime dataHora "date in ultimoStatus"
        string urlFoto
        string email
    }
    GABINETE {
        string nome
        string predio
        string sala
        string andar
        string telefone
        string email "the deputy's actual email"
    }
    DESPESA {
        int ano
        int mes
        string tipoDespesa "text (ref tipoDespesa)"
        string codDocumento "unique per document"
        string tipoDocumento
        long codTipoDocumento
        string dataDocumento
        string numDocumento
        double valorDocumento
        double valorGlosa
        double valorLiquido
        string urlDocumento
        string numRessarcimento
        long codLote
        int parcela
    }
    FORNECEDOR {
        string cnpjCpfFornecedor PK "no endpoint of its own"
        string nomeFornecedor
    }
    DISCURSO {
        datetime dataHoraInicio
        datetime dataHoraFim
        string uriEvento FK "uri"
        string faseEvento "object: titulo, inicio, fim"
        string tipoDiscurso
        string keywords
        string sumario "may contain HTML entities"
        string transcricao
        string urlTexto
        string urlAudio
        string urlVideo
    }
    MANDATO_EXTERNO {
        string cargo
        string siglaUf
        string municipio
        string anoInicio "string"
        string anoFim "string"
        string siglaPartidoEleicao
        string uriPartidoEleicao FK "uri"
    }
    OCUPACAO {
        string titulo
        string entidade
        string entidadeUF
        string entidadePais
        int anoInicio
        int anoFim
    }
    PROFISSAO {
        datetime dataHora
        long codTipoProfissao FK "ref codTipoProfissao"
        string titulo
    }
```

---

## 3. Parties, blocs, leaderships and the Mesa (governing board)

```mermaid
erDiagram
    PARTIDO ||--o{ PARTIDO_STATUS : "current status"
    LEGISLATURA ||--o{ PARTIDO_STATUS : "idLegislatura (string)"
    DEPUTADO |o--o{ PARTIDO_STATUS : "lider (uri)"
    PARTIDO ||--o{ DEPUTADO : "/partidos/{id}/membros"
    LEGISLATURA ||--o{ BLOCO : "idLegislatura (string)"
    BLOCO ||--|{ BLOCO_PARTIDO : "/blocos/{id}/partidos"
    PARTIDO ||--o{ BLOCO_PARTIDO : "only by sigla (id bug)"
    LEGISLATURA ||--o{ LIDERANCA : "/legislaturas/{id}/lideres"
    PARTIDO |o--o{ LIDERANCA : "/partidos/{id}/lideres or bancada.uri"
    BLOCO |o--o{ LIDERANCA : "bancada.uri"
    DEPUTADO ||--o{ LIDERANCA : "parlamentar"
    LEGISLATURA ||--o{ MESA_MEMBRO : "/legislaturas/{id}/mesa"
    DEPUTADO ||--o{ MESA_MEMBRO : "id"

    LEGISLATURA {
        int id PK
        string uri
        date dataInicio
        date dataFim
    }
    PARTIDO {
        long id PK
        string uri
        string sigla "not unique across terms"
        string nome
        int numeroEleitoral
        string urlLogo
        string urlWebSite
        string urlFacebook
    }
    PARTIDO_STATUS {
        datetime data
        string idLegislatura FK "string"
        string situacao "Ativo, Extinto..."
        string totalPosse "number as string"
        string totalMembros "number as string"
        string uriMembros
        string lider "object: uri, nome, uf, urlFoto"
    }
    BLOCO {
        string id PK "string"
        string uri
        string nome
        string idLegislatura FK "string"
        bool federacao
    }
    BLOCO_PARTIDO {
        string idBloco FK "path param"
        long id "BUG: carries the bloc id"
        string sigla FK "only reliable link"
        string nome
    }
    LIDERANCA {
        long idDeputado FK "parlamentar.id"
        int idLegislatura FK "id"
        string titulo "Lider, Vice-Lider, Representante..."
        int codTitulo "only in /partidos/{id}/lideres"
        string bancadaTipo "Partido Politico, Bloco Parlamentar, Governo na CD..."
        string bancadaNome
        string bancadaUri FK "party or bloc uri; empty for Governo/Maioria"
        date dataInicio
        date dataFim "null = current"
    }
    MESA_MEMBRO {
        long id FK "deputy"
        int idLegislatura FK "path param"
        string titulo "Presidente, 1o Secretario..."
        string codTitulo "number as string"
        date dataInicio
        date dataFim "null = current"
    }
```

---

## 4. Parliamentary fronts and groups

```mermaid
erDiagram
    LEGISLATURA ||--o{ FRENTE : "idLegislatura"
    FRENTE ||--|{ FRENTE_MEMBRO : "/frentes/{id}/membros"
    DEPUTADO ||--o{ FRENTE_MEMBRO : "id (deputies only; senators do not appear)"
    DEPUTADO |o--o{ FRENTE : "coordenador"
    GRUPO ||--o{ GRUPO_STATUS : "/grupos/{id}/historico"
    LEGISLATURA ||--o{ GRUPO_STATUS : "idLegislatura (string)"
    DEPUTADO |o--o{ GRUPO_STATUS : "presidenteUri"
    GRUPO ||--o{ GRUPO_MEMBRO : "/grupos/{id}/membros"
    DEPUTADO |o--o{ GRUPO_MEMBRO : "uri (deputy or senator)"

    FRENTE {
        long id PK
        string uri
        string titulo
        int idLegislatura FK "id"
        string telefone
        string email
        string situacao "free text"
        string urlDocumento
        string urlWebsite
        string keywords
        long idCoordenador FK "coordenador.id; may come with only the name"
    }
    FRENTE_MEMBRO {
        long idFrente FK "path param"
        long id FK "deputy"
        int idLegislatura
        string titulo "Coordenador, Membro..."
        int codTitulo
        string dataInicio "always null in responses"
        string dataFim "always null in responses"
    }
    GRUPO {
        long id PK
        string uri
        string nome "e.g. Brasil/Alemanha"
        string anoCriacao "string"
        string resolucaoTitulo
        string resolucaoUri
        string projetoTitulo
        string projetoUri
        string subvencionado "0 or 1"
        string grupoMisto "0 or 1"
        string ativo "0 or 1"
        string observacoes
    }
    GRUPO_STATUS {
        string idLegislatura FK "string"
        datetime dataStatus
        string presidente "name"
        string presidenteUri FK "uri"
        string oficioTitulo
        string oficioAutorTipo
        string oficioAutor
        string oficioAutorUri
        datetime oficioDataApresentacao
        datetime oficioDataPublicacao
        string documentoSGM
        string observacao
    }
    GRUPO_MEMBRO {
        string idLegislatura FK "string"
        int ordemEntrada
        string nome
        string tipo
        string uri FK "uri"
        string cargo
        datetime dataInicio
        datetime dataFim
    }
```

---

## 5. Legislative bodies and events

```mermaid
erDiagram
    ORGAO ||--o{ ORGAO_MEMBRO : "/orgaos/{id}/membros = /deputados/{id}/orgaos"
    DEPUTADO ||--o{ ORGAO_MEMBRO : "id"
    ORGAO }|--o{ EVENTO_ORGAO : "evento.orgaos[]"
    EVENTO ||--|{ EVENTO_ORGAO : "/eventos/{id}/orgaos"
    EVENTO ||--o{ EVENTO_DEPUTADO : "/eventos/{id}/deputados"
    DEPUTADO ||--o{ EVENTO_DEPUTADO : "id"
    EVENTO ||--o| LOCAL_CAMARA : "localCamara"
    EVENTO ||--o{ EVENTO_REQUERIMENTO : "requerimentos"
    PROPOSICAO |o--o{ EVENTO_REQUERIMENTO : "uri"
    EVENTO ||--o{ PAUTA_ITEM : "/eventos/{id}/pauta"
    PROPOSICAO ||--o{ PAUTA_ITEM : "proposicao_"
    PROPOSICAO |o--o{ PAUTA_ITEM : "proposicaoRelacionada_"
    DEPUTADO |o--o{ PAUTA_ITEM : "relator"
    VOTACAO |o--o| PAUTA_ITEM : "uriVotacao"

    ORGAO {
        long id PK
        string uri
        string sigla
        string nome
        string apelido
        long codTipoOrgao FK "ref tipoOrgao"
        string tipoOrgao "type description"
        string nomePublicacao
        string nomeResumido
        datetime dataInicio
        datetime dataInstalacao
        datetime dataFim
        datetime dataFimOriginal
        string sala
        string urlWebsite
    }
    ORGAO_MEMBRO {
        long idOrgao FK "path param / idOrgao"
        long id FK "deputy"
        string titulo "Presidente, Titular, Suplente..."
        int codTitulo "string in /deputados/{id}/orgaos"
        date dataInicio
        date dataFim "null = current"
    }
    EVENTO {
        long id PK
        string uri
        datetime dataHoraInicio
        datetime dataHoraFim
        string situacao "text; no code in the response"
        string descricaoTipo "text; no code in the response"
        string descricao
        string localExterno
        string urlRegistro
        string urlDocumentoPauta
    }
    EVENTO_ORGAO {
        long idEvento FK
        long idOrgao FK "id (summarized orgao)"
    }
    EVENTO_DEPUTADO {
        long idEvento FK
        long id FK "deputy (summary)"
    }
    LOCAL_CAMARA {
        string nome
        string predio
        string sala
        string andar
    }
    EVENTO_REQUERIMENTO {
        string titulo "e.g. REQ 12/2024"
        string uri FK "uri"
    }
    PAUTA_ITEM {
        long idEvento FK
        int ordem
        string topico
        string regime
        int codRegime
        string titulo
        long proposicao_ FK "summarized proposicao object"
        long relator FK "summarized deputado object"
        string textoParecer
        long proposicaoRelacionada_ FK "object; ano/numero as string"
        string uriVotacao FK "uri with a trailing slash"
        string situacaoItem
    }
```

---

## 6. Legislative proposals

`/proposicoes/{id}` returns in `statusProposicao` exactly the last item (highest `sequencia`) of
`/proposicoes/{id}/tramitacoes` (checked against the API).

```mermaid
erDiagram
    PROPOSICAO ||--o{ TRAMITACAO : "/proposicoes/{id}/tramitacoes"
    ORGAO ||--o{ TRAMITACAO : "siglaOrgao / uriOrgao"
    DEPUTADO |o--o{ TRAMITACAO : "uriUltimoRelator"
    PROPOSICAO ||--|{ PROPOSICAO_AUTOR : "/proposicoes/{id}/autores"
    DEPUTADO |o--o{ PROPOSICAO_AUTOR : "uri (if a deputy)"
    ORGAO |o--o{ PROPOSICAO_AUTOR : "uri (if a body)"
    PROPOSICAO ||--o{ PROPOSICAO_TEMA : "/proposicoes/{id}/temas"
    TEMA ||--o{ PROPOSICAO_TEMA : "codTema"
    PROPOSICAO ||--o{ PROPOSICAO_RELACIONADA : "/proposicoes/{id}/relacionadas"
    PROPOSICAO ||--o{ PROPOSICAO_RELACIONADA : "id"
    PROPOSICAO |o--o{ PROPOSICAO : "uriPropPrincipal / Anterior / Posterior"
    ORGAO |o--o{ PROPOSICAO : "uriOrgaoNumerador"

    PROPOSICAO {
        long id PK
        string uri
        string siglaTipo FK "ref siglaTipo (PL, PEC...)"
        int codTipo FK "ref siglaTipo.cod"
        int numero
        int ano
        string ementa
        string ementaDetalhada
        string keywords "comma-separated list"
        datetime dataApresentacao
        string descricaoTipo
        string uriOrgaoNumerador FK "uri"
        string uriAutores
        string uriPropPrincipal FK "uri"
        string uriPropAnterior FK "uri"
        string uriPropPosterior FK "uri"
        string urlInteiroTeor
        string urnFinal
        string texto
        string justificativa
    }
    TRAMITACAO {
        long idProposicao FK "path param"
        int sequencia "order within the proposal"
        datetime dataHora
        string siglaOrgao FK "sigla"
        string uriOrgao FK "uri"
        string uriUltimoRelator FK "uri"
        string regime
        string codTipoTramitacao FK "ref tipoTramitacao (string)"
        string descricaoTramitacao
        int codSituacao FK "ref situacaoProposicao"
        string descricaoSituacao
        string despacho
        string url
        string ambito
        string apreciacao
    }
    PROPOSICAO_AUTOR {
        long idProposicao FK "path param"
        string uri FK "deputy or body"
        string nome
        long codTipo FK "ref tipoAutor"
        string tipo
        int ordemAssinatura
        int proponente "0 or 1"
    }
    PROPOSICAO_TEMA {
        long idProposicao FK "path param"
        int codTema FK
        int relevancia
    }
    TEMA {
        int codTema PK "ref codTema"
        string tema
    }
    PROPOSICAO_RELACIONADA {
        long idProposicao FK "path param"
        long id FK "related; codTipo/numero/ano come as strings"
    }
```

---

## 7. Voting events

```mermaid
erDiagram
    ORGAO ||--o{ VOTACAO : "idOrgao / uriOrgao / siglaOrgao"
    EVENTO |o--o{ VOTACAO : "idEvento / uriEvento"
    PROPOSICAO |o--o{ VOTACAO : "uriProposicaoObjeto"
    VOTACAO ||--o{ VOTACAO_PROPOSICAO : "proposicoesAfetadas / objetosPossiveis"
    PROPOSICAO ||--o{ VOTACAO_PROPOSICAO : "id"
    VOTACAO ||--o{ EFEITO_REGISTRADO : "efeitosRegistrados"
    PROPOSICAO |o--o{ EFEITO_REGISTRADO : "uriProposicao / uriProposicaoCitada"
    VOTACAO ||--o{ VOTO : "/votacoes/{id}/votos"
    DEPUTADO ||--o{ VOTO : "deputado_.id"
    VOTACAO ||--o{ ORIENTACAO : "/votacoes/{id}/orientacoes"
    PARTIDO |o--o{ ORIENTACAO : "codPartidoBloco (type P only)"
    BLOCO |o--o{ ORIENTACAO : "siglaPartidoBloco only (type B)"

    VOTACAO {
        string id PK "idProposicao-seq"
        string uri
        date data
        datetime dataHoraRegistro
        long idOrgao FK "id only in the detail; the list has uri/sigla"
        string siglaOrgao
        long idEvento FK "id only in the detail; the list has uri"
        string proposicaoObjeto "list only; e.g. PL 1234/2024"
        string uriProposicaoObjeto FK "list only; uri, may be null"
        string descricao
        int aprovacao "1, 0 or null"
        string descUltimaAberturaVotacao
        datetime dataHoraUltimaAberturaVotacao
        string ultimaApresentacaoProposicao "object: dataHoraRegistro, descricao, uriProposicaoCitada"
    }
    VOTACAO_PROPOSICAO {
        string idVotacao FK
        long idProposicao FK
        string papel "afetada or objetoPossivel"
    }
    EFEITO_REGISTRADO {
        string uriProposicao FK "uri"
        string tituloProposicao
        string descResultado
        datetime dataHoraResultado
        string uriProposicaoCitada FK "uri"
        string tituloProposicaoCitada
    }
    VOTO {
        string idVotacao FK "path param"
        long idDeputado FK "summarized deputado_"
        string tipoVoto "Sim, Nao, Abstencao, Obstrucao, Artigo 17"
        datetime dataRegistroVoto
    }
    ORIENTACAO {
        string idVotacao FK "path param"
        string codTipoLideranca "P = party, B = bloc/government"
        string siglaPartidoBloco "only link when B"
        long codPartidoBloco FK "party id; null when B"
        string uriPartidoBloco FK "uri; null when B"
        string orientacaoVoto "Sim, Nao, Liberado..."
    }
```

---

## 8. References (lookup tables)

All `/referencias/**` endpoints return the same `{cod, sigla, nome, descricao}` format (`cod` and
`descricao` may be empty). In practice they are ~13 code → description tables:

```mermaid
erDiagram
    REFERENCIA {
        string dominio PK "which list (see table)"
        string cod PK "may be empty"
        string sigla
        string nome
        string descricao
    }
```

| Domain | Endpoint(s) | Used by (field) |
|---|---|---|
| siglaTipo / tiposProposicao | `/referencias/proposicoes/siglaTipo`, `/referencias/tiposProposicao` | PROPOSICAO.siglaTipo, codTipo |
| situacaoProposicao | `/referencias/proposicoes/codSituacao`, `/referencias/situacoesProposicao` | TRAMITACAO.codSituacao |
| tipoTramitacao | `/referencias/proposicoes/codTipoTramitacao`, `/referencias/tiposTramitacao` | TRAMITACAO.codTipoTramitacao |
| tema | `/referencias/proposicoes/codTema` | PROPOSICAO_TEMA.codTema |
| tipoAutor | `/referencias/proposicoes/codTipoAutor`, `/referencias/tiposAutor` | PROPOSICAO_AUTOR.codTipo |
| tipoEvento | `/referencias/eventos/codTipoEvento`, `/referencias/tiposEvento` | `/eventos` filter (the response only has `descricaoTipo`) |
| situacaoEvento | `/referencias/eventos/codSituacaoEvento`, `/referencias/situacoesEvento` | `/eventos` filter (the response only has `situacao`) |
| tipoOrgao | `/referencias/orgaos/codTipoOrgao`, `/referencias/tiposOrgao` | ORGAO.codTipoOrgao |
| situacaoOrgao | `/referencias/orgaos/codSituacao`, `/referencias/situacoesOrgao` | — (reference only) |
| situacaoDeputado | `/referencias/deputados/codSituacao`, `/referencias/situacoesDeputado` | DEPUTADO_STATUS.situacao (by text) |
| tipoProfissao | `/referencias/deputados/codTipoProfissao` | PROFISSAO.codTipoProfissao |
| tipoDespesa | `/referencias/deputados/tipoDespesa` | DESPESA.tipoDespesa (by text) |
| uf | `/referencias/deputados/siglaUF`, `/referencias/uf` | siglaUf in several |

The aggregators `/referencias/deputados`, `/referencias/eventos`, `/referencias/orgaos` and
`/referencias/proposicoes` merely gather the lists above into one object.

---

## Findings that matter for modeling

1. **Links almost always by URI, not by id.** Except for `idLegislatura` and the voting-event detail
   (`idOrgao`, `idEvento`), the API references other entities with `uri*` (e.g. `uriOrgao`,
   `uriEvento`, `uriProposicaoObjeto`). During ingestion the id has to be extracted from the end of the URL.
2. **Some links only by acronym (`sigla`).** `DEPUTADO_STATUS.siglaPartido` (`uriPartido` comes null in
   `ultimoStatus`), bloc guidance (`tipo B`) and `BLOCO_PARTIDO`. A party acronym is **not unique over time**: it has to be resolved together with the
   legislative term/date.
3. **Bug in `/blocos/{id}/partidos`:** the parties' `id` and `uri` carry the bloc's id
   (e.g. PT appears as 584 instead of 36844).
4. **Inconsistent types for the same concept.** `idLegislatura` is an int almost everywhere and a string in
   blocs, groups and party status; `codTitulo` is an int in bodies/fronts and a string in the Mesa and in
   `/deputados/{id}/orgaos`; `ano`/`numero`/`codTipo` are strings in related proposals;
   group booleans come as `"0"`/`"1"`.
5. **The same entity appears in several summarized formats.** The "summarized deputy"
   (`id, nome, siglaPartido, siglaUf, idLegislatura, urlFoto...`) appears in ~10 endpoints with
   small variations; the same goes for proposal, body and voting event.
6. **Implicit entities, with no endpoint of their own:** FORNECEDOR (CNPJ/CPF of the expenses), TEMA,
   GABINETE, LOCAL_CAMARA, event phase.
7. **Associations with validity periods.** Body, Mesa, leadership, front and group memberships have
   `dataInicio`/`dataFim` (null = current); the deputy's and the party's status change per legislative term.
   Only a model with validity periods answers "who was X on a given date".
8. **Time-window defaults.** Without filters, `/eventos` returns ±5 days, `/proposicoes` and
   `/votacoes` only the last 30 days, and `/votacoes` requires `dataInicio`/`dataFim` in the same year.
   Loading the history through the API means iterating over windows.
9. **Pagination** through `links[]` (`self`, `next`, `first`, `last`), with `?pagina=` and `?itens=`
   (voting events: max. 100). `/votacoes/{id}/votos` is not paginated.
10. **Special responses.** `/proposicoes/{id}/votacoes` responds **404** when there are no voting events
    (not an empty list); occupations/professions without data come as one item with everything null;
    `/eventos/{id}/pauta` and `/eventos/{id}/votacoes` only have data for deliberative events;
    guidance only exists in Plenary voting events.
11. **Duplicates within the API itself:** `historico` vs `historico-old`, pairs of `/referencias`
    endpoints with the same content, and `/eventos/{id}/orgaos` identical to the event's `orgaos` field.

---

## 9. How the database stores it

The history and the daily updates come from the Chamber's bulk files (`dadosabertos.camara.leg.br/arquivos`, CSV),
not from the API: one file per resource and year replaces thousands of paginated calls and avoids the time windows
of finding 8. The API is used for legislative terms, parties and single proposals requested on demand. The bulk
files carry the same entities with flatter columns (for example `idPartido` in the deputies' history, which avoids
finding 2 there). The schema is in `backend/src/main/resources/db/migration` (V1 and V2 for the Chamber's data).

| API entity | Table in `core` | Notes |
|---|---|---|
| LEGISLATURA | `legislatura` | The term number is the key (57) |
| PARTIDO | `partido` | `sigla` indexed, not unique |
| DEPUTADO, DEPUTADO_STATUS | `deputado`, `deputado_mandato` | Status history with `inicio`/`fim` (null = current); `deputado.email` is the GABINETE email |
| ORGAO, ORGAO_MEMBRO | `orgao`, `membro_orgao` | Membership with `inicio`/`fim` |
| FRENTE, FRENTE_MEMBRO | `frente`, `membro_frente` | No membership dates: the API sends them null |
| PROPOSICAO | `proposicao` | The last processing step is copied into it (`situacao_id`, `orgao_atual_id`, `relator_atual_id`...) to filter without joining `tramitacao`; full-text index on `ementa` + `keywords` |
| TRAMITACAO, PROPOSICAO_AUTOR, PROPOSICAO_TEMA | `tramitacao`, `autoria`, `proposicao_tema` | Authors that are neither a deputy nor a body keep only the name |
| EVENTO, EVENTO_ORGAO, EVENTO_DEPUTADO | `evento`, `evento_orgao`, `presenca_evento` | Type and status stored by description, as the files carry them |
| VOTACAO, VOTACAO_PROPOSICAO | `votacao`, `votacao_proposicao` | `papel` 1 = afetada, 2 = objeto possível |
| VOTO | `voto` | Partitioned by legislative term; keeps the deputy's party on the date of the vote |
| ORIENTACAO | `orientacao` | `sigla` + `tipo_lideranca`; `partido_id` only for party guidance (type P) |
| DESPESA, FORNECEDOR | `despesa`, `fornecedor` | Partitioned by year, amounts in cents; supplier by CNPJ/CPF digits |
| References, TEMA | `uf`, `opcao_voto`, `tipo_despesa`, `tipo_proposicao`, `situacao_proposicao`, `tipo_tramitacao`, `tipo_autor`, `tipo_orgao`, `tipo_evento`, `situacao_evento`, `tema` | `smallint` keys |

Not stored: BLOCO, GRUPO, LIDERANCA, MESA_MEMBRO, DISCURSO, MANDATO_EXTERNO, OCUPACAO, PROFISSAO, PAUTA_ITEM,
EVENTO_REQUERIMENTO and PROPOSICAO_RELACIONADA (of the links between proposals, only `uriPropPrincipal` is kept,
as `proposicao.proposicao_principal_id`).

How the findings are handled:

- **Keys (1, 4).** Every Chamber entity has an internal integer key plus `id_camara` (unique); the voting-event id
  stays as text only in `votacao.id_camara`. Load scripts extract ids from URIs with `core.id_da_uri` and convert
  numbers sent as text into numeric types.
- **Acronyms (2, 3).** Guidance keeps the bloc or leadership acronym as text and links to a party only by its URI.
  The allowance file has only the party acronym, so each expense takes the most recent party with that acronym.
- **Repeated summaries (5, 6).** Each entity is stored once and referenced by key. Supplier and topic have tables of
  their own; supplier, deputy and front names have trigram indexes for accent- and typo-tolerant search.
- **Validity (7).** `deputado_mandato` answers "which party and state on a given date" and is the base of roll-call
  attendance (only periods in office count).
