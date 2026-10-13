# API de Dados Abertos da Câmara — modelo entidade-relacionamento

Mapa de como a API v2 (`https://dadosabertos.camara.leg.br/api/v2`) organiza os dados, montado a partir
dos 79 endpoints, dos DTOs `infrastructure/camara/dto/*Raw.java` (que espelham o JSON real) e de chamadas
à API em 2026-10-09.

Os nomes de entidades e atributos são os **da API**, sem tradução nem normalização: este documento é o
ponto de partida para o modelo interno, não o modelo interno.

Convenções dos diagramas:

- `PK` = identificador próprio na API; `FK` = referência a outra entidade.
- O comentário de cada FK diz **como** a API expressa a ligação: `id`, `uri` (precisa extrair o id do fim
  da URL) ou `sigla` (sem id — ligação fraca, ver [Achados](#achados-que-importam-para-a-modelagem)).
- Entidades com nome em maiúsculas e sem endpoint próprio (ex.: `GABINETE`, `FORNECEDOR`) estão
  embutidas no JSON de outra entidade.
- Uma entidade que aparece sem atributos num diagrama está detalhada em outro.

---

## 1. Visão geral

Só as entidades que têm endpoint próprio (`/recurso/{id}`) e as ligações entre elas.

```mermaid
erDiagram
    LEGISLATURA ||--o{ DEPUTADO      : "mandatos (historico)"
    LEGISLATURA ||--o{ BLOCO         : "vigora em"
    LEGISLATURA ||--o{ FRENTE        : "criada em"
    LEGISLATURA ||--o{ GRUPO         : "status por legislatura"
    LEGISLATURA ||--o{ DEPUTADO      : "mesa diretora"
    LEGISLATURA ||--o{ DEPUTADO      : "liderancas"

    PARTIDO     |o--o{ DEPUTADO      : "filiacao (sigla)"
    BLOCO       }o--o{ PARTIDO       : "compoe"
    PARTIDO     |o--o{ DEPUTADO      : "lider / vice-lider"

    FRENTE      }o--o{ DEPUTADO      : "membros"
    GRUPO       }o--o{ DEPUTADO      : "membros"
    ORGAO       }o--o{ DEPUTADO      : "membros"

    ORGAO       }o--o{ EVENTO        : "realiza"
    EVENTO      }o--o{ DEPUTADO      : "presenca"
    EVENTO      }o--o{ PROPOSICAO    : "pauta"
    EVENTO      |o--o{ VOTACAO       : "ocorre em"
    ORGAO       ||--o{ VOTACAO       : "vota"

    PROPOSICAO  }o--o{ DEPUTADO      : "autoria"
    PROPOSICAO  }o--o{ ORGAO         : "autoria / tramitacao"
    PROPOSICAO  }o--o{ PROPOSICAO    : "relacionadas"
    PROPOSICAO  |o--o{ VOTACAO       : "objeto"
    VOTACAO     }o--o{ PROPOSICAO    : "afetadas"
    VOTACAO     }o--o{ DEPUTADO      : "votos"
    VOTACAO     }o--o{ PARTIDO       : "orientacoes"
```

| Entidade | Endpoints de origem | Chave na API |
|---|---|---|
| LEGISLATURA | `/legislaturas`, `/legislaturas/{id}` | `id` int (ex.: 57) |
| DEPUTADO | `/deputados`, `/deputados/{id}`, + resumo em ~10 outros endpoints | `id` long |
| PARTIDO | `/partidos`, `/partidos/{id}` | `id` long |
| BLOCO | `/blocos`, `/blocos/{id}` | `id` **string** (ex.: "584") |
| FRENTE | `/frentes`, `/frentes/{id}`, `/deputados/{id}/frentes` | `id` long |
| GRUPO | `/grupos`, `/grupos/{id}` | `id` long |
| ORGAO | `/orgaos`, `/orgaos/{id}`, + resumo em eventos | `id` long |
| EVENTO | `/eventos`, `/eventos/{id}`, `/deputados/{id}/eventos`, `/orgaos/{id}/eventos` | `id` long |
| PROPOSICAO | `/proposicoes`, `/proposicoes/{id}`, + resumo em pauta e votações | `id` long |
| VOTACAO | `/votacoes`, `/votacoes/{id}`, `/proposicoes/{id}/votacoes`, `/orgaos/{id}/votacoes`, `/eventos/{id}/votacoes` | `id` **string** `"{idProposicao}-{seq}"` (ex.: "2313792-92") |

---

## 2. Deputados

`/deputados/{id}` traz os dados pessoais (estáveis); a "situação" do deputado em cada legislatura
(partido, UF, nome eleitoral, gabinete) vem em `ultimoStatus` e, ao longo do tempo, em
`/deputados/{id}/historico`.

```mermaid
erDiagram
    DEPUTADO ||--o{ DEPUTADO_STATUS : "historico (ultimoStatus = mais recente)"
    LEGISLATURA ||--o{ DEPUTADO_STATUS : "idLegislatura"
    PARTIDO |o--o{ DEPUTADO_STATUS : "siglaPartido / uriPartido"
    DEPUTADO_STATUS ||--o| GABINETE : "so no ultimoStatus"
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
        date dataFalecimento "null se vivo"
        string ufNascimento
        string municipioNascimento
        string escolaridade
        string urlWebsite
        string redeSocial "lista de URLs"
    }
    DEPUTADO_STATUS {
        long id FK "id do deputado"
        int idLegislatura FK "id"
        string nome "nome parlamentar"
        string nomeEleitoral
        string siglaPartido FK "sigla; uriPartido costuma vir null no ultimoStatus"
        string siglaUf
        string situacao "ex.: Exercicio, Licenca"
        string condicaoEleitoral "Titular, Suplente"
        string descricaoStatus
        datetime dataHora "data no ultimoStatus"
        string urlFoto
        string email
    }
    GABINETE {
        string nome
        string predio
        string sala
        string andar
        string telefone
        string email "email real do deputado"
    }
    DESPESA {
        int ano
        int mes
        string tipoDespesa "texto (ref tipoDespesa)"
        string codDocumento "unico por documento"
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
        string cnpjCpfFornecedor PK "sem endpoint proprio"
        string nomeFornecedor
    }
    DISCURSO {
        datetime dataHoraInicio
        datetime dataHoraFim
        string uriEvento FK "uri"
        string faseEvento "objeto: titulo, inicio, fim"
        string tipoDiscurso
        string keywords
        string sumario "pode ter entidades HTML"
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

## 3. Partidos, blocos, lideranças e Mesa

```mermaid
erDiagram
    PARTIDO ||--o{ PARTIDO_STATUS : "status atual"
    LEGISLATURA ||--o{ PARTIDO_STATUS : "idLegislatura (string)"
    DEPUTADO |o--o{ PARTIDO_STATUS : "lider (uri)"
    PARTIDO ||--o{ DEPUTADO : "/partidos/{id}/membros"
    LEGISLATURA ||--o{ BLOCO : "idLegislatura (string)"
    BLOCO ||--|{ BLOCO_PARTIDO : "/blocos/{id}/partidos"
    PARTIDO ||--o{ BLOCO_PARTIDO : "so pela sigla (bug de id)"
    LEGISLATURA ||--o{ LIDERANCA : "/legislaturas/{id}/lideres"
    PARTIDO |o--o{ LIDERANCA : "/partidos/{id}/lideres ou bancada.uri"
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
        string sigla "nao unica entre legislaturas"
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
        string totalPosse "numero como string"
        string totalMembros "numero como string"
        string uriMembros
        string lider "objeto: uri, nome, uf, urlFoto"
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
        long id "BUG: vem o id do bloco"
        string sigla FK "unica ligacao confiavel"
        string nome
    }
    LIDERANCA {
        long idDeputado FK "parlamentar.id"
        int idLegislatura FK "id"
        string titulo "Lider, Vice-Lider, Representante..."
        int codTitulo "so em /partidos/{id}/lideres"
        string bancadaTipo "Partido Politico, Bloco Parlamentar, Governo na CD..."
        string bancadaNome
        string bancadaUri FK "uri de partido ou bloco; vazio p/ Governo/Maioria"
        date dataInicio
        date dataFim "null = vigente"
    }
    MESA_MEMBRO {
        long id FK "deputado"
        int idLegislatura FK "path param"
        string titulo "Presidente, 1o Secretario..."
        string codTitulo "numero como string"
        date dataInicio
        date dataFim "null = vigente"
    }
```

---

## 4. Frentes e grupos

```mermaid
erDiagram
    LEGISLATURA ||--o{ FRENTE : "idLegislatura"
    FRENTE ||--|{ FRENTE_MEMBRO : "/frentes/{id}/membros"
    DEPUTADO ||--o{ FRENTE_MEMBRO : "id (so deputados; senadores nao aparecem)"
    DEPUTADO |o--o{ FRENTE : "coordenador"
    GRUPO ||--o{ GRUPO_STATUS : "/grupos/{id}/historico"
    LEGISLATURA ||--o{ GRUPO_STATUS : "idLegislatura (string)"
    DEPUTADO |o--o{ GRUPO_STATUS : "presidenteUri"
    GRUPO ||--o{ GRUPO_MEMBRO : "/grupos/{id}/membros"
    DEPUTADO |o--o{ GRUPO_MEMBRO : "uri (deputado ou senador)"

    FRENTE {
        long id PK
        string uri
        string titulo
        int idLegislatura FK "id"
        string telefone
        string email
        string situacao "texto livre"
        string urlDocumento
        string urlWebsite
        string keywords
        long idCoordenador FK "coordenador.id; pode vir so o nome"
    }
    FRENTE_MEMBRO {
        long idFrente FK "path param"
        long id FK "deputado"
        int idLegislatura
        string titulo "Coordenador, Membro..."
        int codTitulo
        string dataInicio "sempre null nas respostas"
        string dataFim "sempre null nas respostas"
    }
    GRUPO {
        long id PK
        string uri
        string nome "ex.: Brasil/Alemanha"
        string anoCriacao "string"
        string resolucaoTitulo
        string resolucaoUri
        string projetoTitulo
        string projetoUri
        string subvencionado "0 ou 1"
        string grupoMisto "0 ou 1"
        string ativo "0 ou 1"
        string observacoes
    }
    GRUPO_STATUS {
        string idLegislatura FK "string"
        datetime dataStatus
        string presidente "nome"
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

## 5. Órgãos e eventos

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
        string tipoOrgao "descricao do tipo"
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
        long id FK "deputado"
        string titulo "Presidente, Titular, Suplente..."
        int codTitulo "string em /deputados/{id}/orgaos"
        date dataInicio
        date dataFim "null = vigente"
    }
    EVENTO {
        long id PK
        string uri
        datetime dataHoraInicio
        datetime dataHoraFim
        string situacao "texto; sem codigo na resposta"
        string descricaoTipo "texto; sem codigo na resposta"
        string descricao
        string localExterno
        string urlRegistro
        string urlDocumentoPauta
    }
    EVENTO_ORGAO {
        long idEvento FK
        long idOrgao FK "id (orgao resumido)"
    }
    EVENTO_DEPUTADO {
        long idEvento FK
        long id FK "deputado (resumo)"
    }
    LOCAL_CAMARA {
        string nome
        string predio
        string sala
        string andar
    }
    EVENTO_REQUERIMENTO {
        string titulo "ex.: REQ 12/2024"
        string uri FK "uri"
    }
    PAUTA_ITEM {
        long idEvento FK
        int ordem
        string topico
        string regime
        int codRegime
        string titulo
        long proposicao_ FK "objeto proposicao resumido"
        long relator FK "objeto deputado resumido"
        string textoParecer
        long proposicaoRelacionada_ FK "objeto; ano/numero como string"
        string uriVotacao FK "uri com barra no final"
        string situacaoItem
    }
```

---

## 6. Proposições

`/proposicoes/{id}` traz em `statusProposicao` exatamente o último item (maior `sequencia`) de
`/proposicoes/{id}/tramitacoes` (conferido na API).

```mermaid
erDiagram
    PROPOSICAO ||--o{ TRAMITACAO : "/proposicoes/{id}/tramitacoes"
    ORGAO ||--o{ TRAMITACAO : "siglaOrgao / uriOrgao"
    DEPUTADO |o--o{ TRAMITACAO : "uriUltimoRelator"
    PROPOSICAO ||--|{ PROPOSICAO_AUTOR : "/proposicoes/{id}/autores"
    DEPUTADO |o--o{ PROPOSICAO_AUTOR : "uri (se deputado)"
    ORGAO |o--o{ PROPOSICAO_AUTOR : "uri (se orgao)"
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
        string keywords "lista separada por virgula"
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
        int sequencia "ordem dentro da proposicao"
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
        string uri FK "deputado ou orgao"
        string nome
        long codTipo FK "ref tipoAutor"
        string tipo
        int ordemAssinatura
        int proponente "0 ou 1"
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
        long id FK "relacionada; codTipo/numero/ano vem como string"
    }
```

---

## 7. Votações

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
    PARTIDO |o--o{ ORIENTACAO : "codPartidoBloco (so tipo P)"
    BLOCO |o--o{ ORIENTACAO : "so siglaPartidoBloco (tipo B)"

    VOTACAO {
        string id PK "idProposicao-seq"
        string uri
        date data
        datetime dataHoraRegistro
        long idOrgao FK "id so no detalhe; lista traz uri/sigla"
        string siglaOrgao
        long idEvento FK "id so no detalhe; lista traz uri"
        string proposicaoObjeto "ex.: PL 1234/2024"
        string uriProposicaoObjeto FK "uri; pode ser null"
        string descricao
        int aprovacao "1, 0 ou null"
        string descUltimaAberturaVotacao
        datetime dataHoraUltimaAberturaVotacao
        string ultimaApresentacaoProposicao "objeto: data, descricao, uri citada"
    }
    VOTACAO_PROPOSICAO {
        string idVotacao FK
        long idProposicao FK
        string papel "afetada ou objetoPossivel"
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
        long idDeputado FK "deputado_ resumido"
        string tipoVoto "Sim, Nao, Abstencao, Obstrucao, Artigo 17"
        datetime dataRegistroVoto
    }
    ORIENTACAO {
        string idVotacao FK "path param"
        string codTipoLideranca "P = partido, B = bloco/governo"
        string siglaPartidoBloco "unica ligacao quando B"
        long codPartidoBloco FK "id do partido; null quando B"
        string uriPartidoBloco FK "uri; null quando B"
        string orientacaoVoto "Sim, Nao, Liberado..."
    }
```

---

## 8. Referências (tabelas de domínio)

Todos os `/referencias/**` devolvem o mesmo formato `{cod, sigla, nome, descricao}` (`cod` e
`descricao` podem vir vazios). Na prática são ~13 tabelas de código → descrição:

```mermaid
erDiagram
    REFERENCIA {
        string dominio PK "qual lista (ver tabela)"
        string cod PK "pode vir vazio"
        string sigla
        string nome
        string descricao
    }
```

| Domínio | Endpoint(s) | Usado por (campo) |
|---|---|---|
| siglaTipo / tiposProposicao | `/referencias/proposicoes/siglaTipo`, `/referencias/tiposProposicao` | PROPOSICAO.siglaTipo, codTipo |
| situacaoProposicao | `/referencias/proposicoes/codSituacao`, `/referencias/situacoesProposicao` | TRAMITACAO.codSituacao |
| tipoTramitacao | `/referencias/proposicoes/codTipoTramitacao`, `/referencias/tiposTramitacao` | TRAMITACAO.codTipoTramitacao |
| tema | `/referencias/proposicoes/codTema` | PROPOSICAO_TEMA.codTema |
| tipoAutor | `/referencias/proposicoes/codTipoAutor`, `/referencias/tiposAutor` | PROPOSICAO_AUTOR.codTipo |
| tipoEvento | `/referencias/eventos/codTipoEvento`, `/referencias/tiposEvento` | filtro de `/eventos` (a resposta só tem `descricaoTipo`) |
| situacaoEvento | `/referencias/eventos/codSituacaoEvento`, `/referencias/situacoesEvento` | filtro de `/eventos` (a resposta só tem `situacao`) |
| tipoOrgao | `/referencias/orgaos/codTipoOrgao`, `/referencias/tiposOrgao` | ORGAO.codTipoOrgao |
| situacaoOrgao | `/referencias/orgaos/codSituacao`, `/referencias/situacoesOrgao` | — (só referência) |
| situacaoDeputado | `/referencias/deputados/codSituacao`, `/referencias/situacoesDeputado` | DEPUTADO_STATUS.situacao (por texto) |
| tipoProfissao | `/referencias/deputados/codTipoProfissao` | PROFISSAO.codTipoProfissao |
| tipoDespesa | `/referencias/deputados/tipoDespesa` | DESPESA.tipoDespesa (por texto) |
| uf | `/referencias/deputados/siglaUF`, `/referencias/uf` | siglaUf em vários |

Os agregadores `/referencias/deputados`, `/referencias/eventos`, `/referencias/orgaos` e
`/referencias/proposicoes` só reúnem as listas acima num objeto.

---

## Achados que importam para a modelagem

1. **Ligações quase sempre por URI, não por id.** Exceto `idLegislatura` e o detalhe de votação
   (`idOrgao`, `idEvento`), a API referencia outras entidades com `uri*` (ex.: `uriOrgao`,
   `uriEvento`, `uriProposicaoObjeto`). Na ingestão é preciso extrair o id do fim da URL.
2. **Algumas ligações só por sigla.** `DEPUTADO_STATUS.siglaPartido` (a `uriPartido` vem null no
   `ultimoStatus`), orientação de bloco (`tipo B`) e `BLOCO_PARTIDO`. Sigla de partido **não é única no tempo**: precisa ser resolvida junto com a
   legislatura/data.
3. **Bug em `/blocos/{id}/partidos`:** `id` e `uri` dos partidos vêm com o id do bloco
   (ex.: PT aparece como 584 em vez de 36844).
4. **Tipos inconsistentes para o mesmo conceito.** `idLegislatura` é int em quase tudo e string em
   blocos, grupos e status de partido; `codTitulo` é int em órgãos/frentes e string na Mesa e em
   `/deputados/{id}/orgaos`; `ano`/`numero`/`codTipo` são string em proposições relacionadas;
   booleanos de grupos vêm como `"0"`/`"1"`.
5. **A mesma entidade aparece em vários formatos resumidos.** O "deputado resumido"
   (`id, nome, siglaPartido, siglaUf, idLegislatura, urlFoto...`) aparece em ~10 endpoints com
   pequenas variações; o mesmo vale para proposição, órgão e votação. No banco, guardar uma vez e
   referenciar.
6. **Entidades implícitas, sem endpoint próprio:** FORNECEDOR (CNPJ/CPF das despesas), TEMA,
   GABINETE, LOCAL_CAMARA, fase de evento. Fornecedor e tema são bons candidatos a tabelas
   próprias para busca.
7. **Associações com vigência.** Membros de órgão, Mesa, liderança, frente e grupo têm
   `dataInicio`/`dataFim` (null = vigente); o status do deputado e do partido muda por legislatura.
   Um modelo com histórico (vigência) responde "quem era X em tal data".
8. **Padrões de janela de tempo.** Sem filtros, `/eventos` traz ±5 dias, `/proposicoes` e
   `/votacoes` só os últimos 30 dias, e `/votacoes` exige `dataInicio`/`dataFim` no mesmo ano.
   Uma carga completa precisa iterar por janelas.
9. **Paginação** por `links[]` (`self`, `next`, `first`, `last`), com `?pagina=` e `?itens=`
   (votações: máx. 100). `/votacoes/{id}/votos` não é paginado.
10. **Respostas especiais.** `/proposicoes/{id}/votacoes` responde **404** quando não há votações
    (não lista vazia); ocupações/profissões sem dados vêm como um item com tudo null;
    `/eventos/{id}/pauta` e `/eventos/{id}/votacoes` só têm dados em eventos deliberativos;
    orientações só existem em votações do Plenário.
11. **Duplicatas na própria API:** `historico` vs `historico-old`, pares de `/referencias`
    com o mesmo conteúdo, e `/eventos/{id}/orgaos` igual ao campo `orgaos` do evento.
