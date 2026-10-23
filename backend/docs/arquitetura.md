# NexoPúblico — objetivo e arquitetura do backend

Este documento define **para que serve o projeto**, **o contrato de cada camada** e **como uma requisição
percorre a arquitetura**. Ele é a referência para escrever código novo: em caso de dúvida sobre onde algo
deve ficar, a resposta está aqui.

Documentos relacionados:

- [`camara-api-er.md`](camara-api-er.md): como a API da Câmara organiza os dados.
- `relatorio-api-camara-modelagem.pdf`: pesquisa da API e proposta de modelagem.
- `relatorio-filtros-e-metricas.pdf`: filtros e métricas que a aplicação oferece.
- [`spec-circulacao.md`](spec-circulacao.md): prévias, citação, sitemap, base para download, gráficos
  incorporáveis, feeds e origem das visitas.
- [`spec-contas-ia-infra.md`](spec-contas-ia-infra.md): contas, alertas por e-mail, chave de API, relatórios com
  IA usando a chave do usuário e a infraestrutura de menor custo (proposta).

---

## 1. Objetivo do projeto

### 1.1 O produto

O **NexoPúblico** transforma os dados abertos da Câmara dos Deputados em pesquisas e métricas fáceis de
entender: quanto cada deputado gasta, como vota, o que propõe e como os projetos andam. Qualquer pessoa
pode pesquisar com filtros (deputado, partido, UF, tema, período, texto) e cada número vem com a
explicação de como foi calculado.

### 1.2 O portfólio

O projeto é também a vitrine técnica de um desenvolvedor backend. Por isso:

- **Precisa funcionar de verdade e estar aberto:** quem avalia deve conseguir usar a aplicação em
  poucos cliques, sem cadastro.
- **Precisa mostrar decisões de engenharia, não só código:** arquitetura em camadas com contratos
  claros, modelagem de dados pensada para consulta, ingestão de dados públicos em volume, análise
  numérica eficiente e rastreabilidade de cada dado até sua origem.
- **Precisa ser explicável:** a página "Sobre o projeto" e esta pasta `docs/` contam o porquê de cada
  escolha.

### 1.3 O que demonstra

| Competência | Onde aparece |
|---|---|
| Arquitetura em camadas com dependências controladas | Seções 3 e 4 deste documento |
| Integração com API externa | `infrastructure/camara`: DTOs dos 79 endpoints, clients, testes contra a API real |
| Ingestão de dados em volume | Arquivos anuais da Câmara via `COPY` + scripts SQL; recarga diária do ano corrente, pulada pelo hash quando nada mudou (seção 4.2) |
| Modelagem para consulta | Esquemas `controle` / `core` / `leitura`, chaves inteiras, partições, resumos |
| Processamento numérico | Matriz de votos em memória (proximidade, fidelidade, coesão) |
| API pública segura | Validação, limite de requisições, timeouts, paginação limitada, documentação OpenAPI |
| Testes de integração | Postgres real embutido e arquivos da Câmara servidos localmente: API e ingestão testadas sem Docker nem internet (seção 7) |

---

## 2. Princípios

1. **O banco é a fonte da aplicação, não um cache.** A API da Câmara só alimenta o banco. Uma pesquisa
   de visitante **nunca** chama a Câmara diretamente.
2. **Dependências apontam para dentro.** `core` não depende de nada; quem está fora depende de quem
   está dentro (seção 3.2).
3. **Cada camada tem seu próprio formato de dado.** HTTP usa `Request`/`Response`, a aplicação usa
   `DTO`, o domínio usa modelos do `core`, o banco usa entidades JPA, a Câmara usa `Raw`. A conversão
   entre eles é explícita, feita por mappers.
4. **Um caso de uso = uma classe = uma operação.** Cada caso de uso é um pipeline curto de passos,
   testável isoladamente.
5. **Regra de negócio fica no `core`, puro.** Cálculos como fidelidade, coesão e "acima do padrão" são
   funções sem Spring, sem banco e sem HTTP.

---

## 3. Camadas

### 3.1 Pacotes

```
br.dev.gfmachado.nexopublico
├── presentation            Adaptadores de entrada (HTTP e agendamentos)
│   ├── agendamento         Cargas agendadas e consumidor da fila sob demanda
│   ├── api                 Interfaces dos endpoints: rotas + documentação OpenAPI
│   ├── controller          Implementações das interfaces de api
│   ├── mapping             Conversões HTTP: Request→DTO e ResultadoDTO→Response
│   ├── request             XRequest: parâmetros recebidos
│   ├── response            XResponse: JSON devolvido
│   └── validation          Validadores customizados e tratamento global de erros
├── application             Orquestração
│   ├── dto                 XDTO: entrada e saída dos services e casos de uso
│   ├── mapping             Conversões de entrada externa: Raw da Câmara→modelo do core
│   ├── service             Fachada por funcionalidade: transação, cache, escolha do caso de uso
│   └── usecases
│       ├── contracts       Contrato genérico de caso de uso
│       └── cases           Uma classe por caso de uso, agrupadas por funcionalidade
├── core                    Domínio puro
│   ├── model               Modelos de domínio (records e classes sem anotações de framework)
│   ├── rule                Regras e cálculos (fidelidade, coesão, outliers...)
│   ├── port                Interfaces que o core precisa (ex.: repositórios)
│   └── exception           Exceções de domínio
├── repository              Persistência (implementa as portas do core)
│   ├── entity              Entidades JPA
│   ├── jpa                 Spring Data repositories
│   ├── mapping             Entidade JPA ↔ modelo do core
│   └── adapter             Implementações das portas do core
└── infrastructure          Integrações externas e configuração técnica
    ├── camara              Clients e DTOs Raw da API da Câmara (camara/arquivo: arquivos anuais em massa)
    ├── cache               Cache em memória das leituras caras (limpo ao fim de cada carga)
    ├── documentacao        Cabeçalho do OpenAPI (springdoc): /swagger-ui.html e /v3/api-docs
    ├── exportacao          Arquivos da base para download em disco (publicação atômica)
    └── seguranca           Spring Security: /api público (GET), /admin e /interno com autenticação; limite por IP
```

### 3.2 Regra de dependência

```mermaid
flowchart LR
    P[presentation] --> A[application]
    A --> C[core]
    R[repository] --> C
    A --> I[infrastructure/camara]
    P -.-> C
```

| Camada | Pode depender de | Não pode depender de |
|---|---|---|
| `presentation` | `application`; exceções do `core` (para traduzir em HTTP) | `repository`, `infrastructure` |
| `application` | `core`, `infrastructure/camara` (só nos casos de uso de sincronização) | `presentation`, `repository` (usa as portas do `core`) |
| `core` | nada além do JDK | qualquer outra camada, Spring, JPA, Jackson |
| `repository` | `core` (implementa as portas) | `application`, `presentation` |
| `infrastructure` | bibliotecas externas | `application`, `presentation`, `repository` |

O `application` enxerga o banco **somente pelas portas do `core`**; o Spring injeta as implementações de
`repository/adapter`.

### 3.3 Contrato de cada camada

#### presentation/api

Interface por funcionalidade com as rotas, os parâmetros e a documentação OpenAPI (springdoc gera o
Swagger UI a partir delas). Não tem lógica. `@ParameterObject` faz cada campo do `Request` aparecer como
um query param na documentação.

```java
@Tag(name = "Deputados")
@RequestMapping("/api/deputados")
public interface DeputadosApi {

    @Operation(summary = "Gastos da cota parlamentar")
    @GetMapping("/{id}/gastos")
    GastosDeputadoResponse gastos(@PathVariable int id, @Valid @ParameterObject GastosDeputadoRequest request);
}
```

#### presentation/controller

Implementa a interface de `api`. Faz só três coisas: converte o `Request` em `DTO`, chama o service e
converte o resultado em `Response`.

```java
@RestController
public class DeputadosController implements DeputadosApi {

    private final DeputadosService service;
    private final GastosDeputadoMapper mapper;

    @Override
    public GastosDeputadoResponse gastos(long id, GastosDeputadoRequest request) {
        GastosDeputadoFiltroDTO filtro = mapper.toDto(id, request);
        return mapper.toResponse(service.buscarGastos(filtro));
    }
}
```

- **Não pode:** ter regra de negócio, acessar portas/repositórios, montar consultas.

#### presentation/request e presentation/response

Records imutáveis que espelham o contrato HTTP público. Validação declarativa (Bean Validation) no
`Request`. O `Response` é o que o frontend consome: muda só com versionamento da API.

```java
public record GastosDeputadoRequest(
        @Min(2019) Integer ano,
        @Min(1) @Max(12) Integer mes,
        String categoria,
        @Min(1) Integer pagina,
        @Min(1) @Max(50) Integer itens
) {}
```

#### presentation/validation

Validadores customizados (ex.: intervalo de datas válido, ano dentro da legislatura) e o
`@RestControllerAdvice` que traduz exceções em respostas de erro (seção 5).

#### application/dto

Records que são a entrada e a saída dos services e casos de uso. Independem de HTTP: o mesmo DTO serve
a um controller, a um agendamento ou a um teste.

#### application/mapping

Conversões explícitas, sem regra de negócio:

| Mapper | Pacote | Converte |
|---|---|---|
| `XMapper` (leitura) | `presentation/mapping` | `XRequest` → `XDTO`; `XResultadoDTO` → `XResponse` |
| `XRawMapper` (sincronização) | `application/mapping` | `*Raw` da Câmara → modelos do `core` (URI→id, sigla→id, texto→tipo numérico) |

Os mappers HTTP ficam em `presentation`, não em `application`: o `application` não pode conhecer
`Request`/`Response` (regra da seção 3.2). Todo `XRawMapper` tem uma constante `VERSAO`, gravada em
`controle.carga.versao_mapeamento`; ao mudar uma regra de conversão, incremente-a.

#### application/service

Um service por funcionalidade do produto (`DeputadosService`, `GastosService`, `VotacoesService`,
`ProposicoesService`, `PartidosService`, `AnalisesService`, `SincronizacaoService`). É a fachada da
aplicação:

- define a **transação** (`@Transactional(readOnly = true)` na leitura);
- aplica **cache** onde fizer sentido;
- escolhe e chama o caso de uso; pode encadear mais de um quando a operação exigir.

- **Não pode:** conter o passo a passo da operação (isso é do caso de uso), conhecer `Request`/`Response`.

#### application/usecases

`contracts` contém o contrato genérico; `cases` contém uma classe por operação, agrupadas por
funcionalidade.

```java
// usecases/contracts
public interface Usecase<E, S> {
    S executar(E entrada);
}

// usecases/cases/deputados
@Component
public class BuscarGastosDeputadoUsecase implements Usecase<GastosDeputadoFiltroDTO, GastosDeputadoResultadoDTO> {

    private final DeputadoPorta deputados;
    private final DespesaPorta despesas;
    private final ResumoGastosPorta resumos;

    @Override
    public GastosDeputadoResultadoDTO executar(GastosDeputadoFiltroDTO filtro) {
        Deputado deputado = deputados.buscar(filtro.idDeputado())
                .orElseThrow(() -> new RecursoNaoEncontradoException("deputado", filtro.idDeputado()));
        Pagina<Despesa> pagina = despesas.buscar(filtro.toCriterio());
        Map<Categoria, Valor> medianas = resumos.medianasPorCategoria(filtro.ano());
        List<DespesaAvaliada> avaliadas = AvaliacaoGasto.avaliar(pagina.itens(), medianas);   // core/rule
        return GastosDeputadoResultadoDTO.de(deputado, avaliadas, pagina);
    }
}
```

- Nome no formato **verbo + objeto + `Usecase`**: `BuscarGastosDeputadoUsecase`,
  `CompararDeputadosUsecase`, `SincronizarVotacoesUsecase`.
- **Não pode:** conhecer HTTP, entidades JPA ou Spring Data. Acessa dados só pelas portas do `core`.

#### core

Domínio puro, sem anotações de framework:

- **`model`**: `Deputado`, `Partido`, `Votacao`, `Voto`, `Despesa`, `Proposicao`… e valores
  (`Valor`, `Periodo`, `Pagina<T>`).
- **`rule`**: cálculos e regras (`Fidelidade`, `CoesaoRice`, `AvaliacaoGasto`, `Proximidade`).
- **`port`**: interfaces que o domínio precisa (`DeputadoPorta`, `DespesaPorta`, `CargaPorta`…).
- **`exception`**: `RecursoNaoEncontradoException`, `RegraVioladaException`…

#### repository

Implementa as portas do `core` com JPA:

- **`entity`**: entidades JPA, espelho das tabelas (esquemas `controle`, `core`, `leitura`).
- **`jpa`**: interfaces Spring Data e consultas (projeções para listas e pesquisas).
- **`mapping`**: entidade ↔ modelo do `core`.
- **`adapter`**: classes que implementam as portas, usando `jpa` + `mapping`.

**JPA ou SQL direto?** JPA para tabelas pequenas e operações por entidade (deputado, partido, carga).
Para tabelas grandes e particionadas (`despesa`, `voto`), o adapter usa `JdbcClient` com só as colunas
necessárias e, na carga, `COPY` para uma tabela temporária seguido de `INSERT ... SELECT` que resolve
ids em conjunto. Exemplo: `DespesaAdapter` grava 232 mil lançamentos em poucos segundos.

Para listas e pesquisas, o adapter pode consultar **projeções** (só as colunas necessárias) e
convertê-las direto no modelo de leitura do `core`, sem carregar a entidade inteira.

#### Rotas internas (/interno)

`InternoApi` atende só o servidor do site (HTTP Basic, papel INTERNO), fora da documentação pública:
registro de visitas e de acessos a arquivos e o índice das páginas de detalhe para o sitemap (10.000 ids por
página, o que as listagens públicas, limitadas a 50, não permitem).

`ContaInternaApi` (`/interno/conta/*`, mesma credencial, só com `nexopublico.contas.habilitado=true`) atende as
páginas de conta do site: cadastro (com o perfil: nome, nascimento, UF e perfil de uso, V10) e confirmação, perfil,
entrada, sessão, saída, sessões, recuperação de senha, troca de
e-mail, exclusão e exportação; alertas (`/seguir`, `/deixar-de-seguir`, `/seguimentos`, `/frequencia` e
`/descadastro`, este sem sessão, com o token do link do e-mail; V12); relatórios com IA salvos (`/relatorios`,
`/relatorios/salvar`, `/abrir`, `/excluir`; V13); chaves de API (`/chaves`, `/chaves/criar`, `/chaves/revogar`;
V14). Todas são POST com corpo JSON; o token da sessão vai no corpo, nunca na URL. O navegador nunca fala com essas
rotas: o site guarda o token no cookie `__Host-nexo_sessao` (HttpOnly) e o envia a cada chamada. Os dados ficam no
esquema `conta` (V9), separado dos dados da Câmara.

**Alertas (C2).** `AgendamentoCargas.diario()` chama `AlertasService.enviar` ao fim da carga do ano corrente, para
que uma votação não vire alerta antes de os votos dela chegarem. A novidade é detectada pelo identificador interno
(`core.votacao.id`, `core.proposicao.id`, sequência da tramitação), e não pela carga: as recargas do ano regravam
`carga_id` de todas as linhas. As marcas (`conta.seguimento.marca_*`) começam no máximo existente ao seguir e só
avançam depois do envio confirmado. Fatos com data anterior a 7 dias antes de seguir são ignorados (uma carga de
ano antigo cria linhas novas). `POST /admin/alertas` dispara o mesmo envio à mão.

**Chave de API (C3).** `presentation/filtro/ChaveApiFilter` confere `X-Nexo-Chave` pela aplicação
(`ChavesApiService`, cache de 1 minuto) e deixa na requisição o id da chave ou a marca de chave recusada;
`LimiteRequisicoesFilter` (infrastructure), que roda logo depois, escolhe o balde da chave (`chave:id`,
`NEXO_LIMITE_CHAVE_POR_MINUTO`/`_RAJADA`, padrão 600/100) ou responde 401. Os dois combinam só pelos nomes dos
atributos, sem dependência entre as camadas.

**Relatórios com IA (C4).** A geração acontece no navegador, com a chave do usuário (frontend `/relatorios`); o
backend só guarda o relatório pronto quando a pessoa pede, sem a chave e sem os dados enviados ao modelo.

#### infrastructure/camara

`CamaraConfig`, `CamaraHttpClient`, um client por seção da API e os DTOs `*Raw`; em `camara/arquivo`, o
download dos arquivos em massa (com retomada e SHA-256) e a leitura do arquivo da cota. Só é usado pelos
casos de uso de **sincronização**.

### 3.4 Convenções de nomes

| Tipo | Sufixo | Pacote | Exemplo |
|---|---|---|---|
| Interface de endpoints | `Api` | `presentation/api` | `DeputadosApi` |
| Controller | `Controller` | `presentation/controller` | `DeputadosController` |
| Parâmetros HTTP | `Request` | `presentation/request` | `GastosDeputadoRequest` |
| Resposta HTTP | `Response` | `presentation/response` | `GastosDeputadoResponse` |
| Entrada da aplicação | `FiltroDTO` / `DTO` | `application/dto` | `GastosDeputadoFiltroDTO` |
| Saída da aplicação | `ResultadoDTO` | `application/dto` | `GastosDeputadoResultadoDTO` |
| Mapper HTTP | `Mapper` | `presentation/mapping` | `GastosDeputadoMapper` |
| Mapper de origem externa | `RawMapper` | `application/mapping` | `CotaRawMapper` |
| Service | `Service` | `application/service` | `DeputadosService` |
| Caso de uso | `Usecase` | `application/usecases/cases/<funcionalidade>` | `BuscarGastosDeputadoUsecase` |
| Porta | `Porta` | `core/port` | `DespesaPorta` |
| Entidade JPA | `Entity` | `repository/entity` | `DespesaEntity` |
| Repositório Spring Data | `JpaRepository` | `repository/jpa` | `DespesaJpaRepository` |
| Adapter de porta | `Adapter` | `repository/adapter` | `DespesaAdapter` |
| DTO da Câmara | `Raw` | `infrastructure/camara/dto` | `VotacoesRaw` |

---

## 4. Fluxos

A aplicação tem **dois fluxos independentes**. Eles só se encontram no banco.

### 4.1 Leitura: o visitante pesquisa

Exemplo: `GET /api/deputados/204554/gastos?ano=2024&categoria=COMBUSTIVEL&pagina=1`

```mermaid
sequenceDiagram
    autonumber
    participant H as Cliente HTTP
    participant C as DeputadosController
    participant M as GastosDeputadoMapper
    participant S as DeputadosService
    participant U as BuscarGastosDeputadoUsecase
    participant R as core/rule
    participant P as Portas (repository/adapter)
    participant DB as Postgres

    H->>C: GET /api/deputados/204554/gastos?...
    Note over C: Bean Validation no GastosDeputadoRequest
    C->>M: toDto(id, request)
    M-->>C: GastosDeputadoFiltroDTO
    C->>S: buscarGastos(filtro)
    Note over S: @Transactional(readOnly = true)
    S->>U: executar(filtro)
    U->>P: deputados.buscar(id)
    P->>DB: SELECT core.deputado
    U->>P: despesas.buscar(criterio)
    P->>DB: SELECT core.despesa (filtrado, paginado)
    U->>P: resumos.medianasPorCategoria(ano)
    P->>DB: SELECT leitura.mediana_categoria
    U->>R: AvaliacaoGasto.avaliar(despesas, medianas)
    R-->>U: List<DespesaAvaliada>
    U-->>S: GastosDeputadoResultadoDTO
    S-->>C: GastosDeputadoResultadoDTO
    C->>M: toResponse(resultado)
    M-->>C: GastosDeputadoResponse
    C-->>H: 200 OK + JSON
```

O formato do dado em cada etapa:

```
GastosDeputadoRequest → GastosDeputadoFiltroDTO → [Deputado, Pagina<Despesa>, medianas]
  → List<DespesaAvaliada> → GastosDeputadoResultadoDTO → GastosDeputadoResponse
```

Regras do fluxo de leitura:

- Só lê o nosso banco. **Nenhuma chamada à Câmara.**
- Agregados caros vêm das tabelas do esquema `leitura`, prontas; não são recalculados por requisição.
- Paginação sempre limitada (máximo de 50 itens).

### 4.2 Sincronização: arquivos em massa, agendada ou sob demanda

A Câmara publica arquivos em massa (CSV) e regenera todo dia os do ano corrente. Por isso a carga do
histórico e a sincronização diária são **o mesmo fluxo**: baixar o arquivo, comparar o hash e, se mudou,
importar. A API só é usada onde não há arquivo ou para um item avulso.

| Dados | Fonte | Quando |
|---|---|---|
| Legislaturas e partidos | API | cadastros: semanal (domingo) |
| Deputados e histórico, órgãos e membros, frentes e membros | arquivos únicos | cadastros: semanal |
| Proposições (autores, temas, tramitações), eventos (órgãos, presença), votações (votos, orientações, objetos) | arquivos por ano | ano corrente: diário; em janeiro, também o ano anterior |
| Despesas da cota parlamentar | arquivo anual (zip) | junto com o ano |
| Proposição pedida que não veio nas cargas | API | fila sob demanda, a cada 15 s |

Exemplo: a carga diária de um arquivo do ano (`CarregarAnoUsecase` repete isto para cada arquivo).

```mermaid
sequenceDiagram
    autonumber
    participant J as AgendamentoCargas (cron)
    participant S as SincronizacaoService
    participant U as CarregarArquivoUsecase
    participant K as ArquivosCamaraClient
    participant P as Portas (CargaPorta, ImportacaoArquivoPorta)
    participant DB as Postgres

    J->>S: carregarAno(2026)
    S->>U: executar(VOTACOES, 2026)
    U->>K: baixar(url)
    K-->>U: arquivo local + SHA-256
    U->>P: cargas.hashUltimaConcluida(recurso, url)
    alt mesmo hash da última carga concluída
        U-->>S: SEM_MUDANCAS (nada é regravado)
    else arquivo novo
        U->>P: cargas.iniciar(ARQUIVO_ANUAL, recurso, url, hash...)
        P->>DB: INSERT controle.carga (transação própria)
        U->>P: importacao.importar(recurso, csv)
        P->>DB: CREATE TEMP TABLE stg + COPY stg FROM STDIN
        P->>DB: carga/votacoes.sql: INSERT ... SELECT com ids resolvidos em conjunto
        U->>P: cargas.concluir(lidas, gravadas)
    end
    S->>S: despesas do ano (se algo mudou, RecalcularResumosAnoUsecase)
    S->>S: limpa os caches de leitura
```

Regras do fluxo de sincronização:

- Toda execução cria uma linha em `controle.carga` (fonte, recurso, origem, versão da API, versão do
  mapeamento, período, hash, contagens, status). As entidades raiz recebem `carga_id`.
- **Conversão em conjunto:** nos arquivos, o CSV vai cru para a tabela temporária e o script
  `resources/carga/{recurso}.sql` converte tudo de uma vez (URI→id com `core.id_da_uri`, sigla→id, texto→tipo).
  Na API e no arquivo da cota, a conversão é feita em Java pelos `XRawMapper`.
- Ao final, recalcula só os resumos do ano afetado (`leitura.*`). A presença em votações usa como denominador as
  votações nominais do Plenário ocorridas durante o mandato em exercício (`core.deputado_mandato`). O histórico da
  Câmara às vezes deixa o último mandato aberto em "Exercício" depois da saída (ex.: renúncia para assumir uma
  prefeitura); por isso, um ano sem nenhum voto e sem nenhuma presença em reunião sai do denominador
  (`ResumoAtividadeAdapter.recalcularPresencaEProducao`).
- Resultado das votações (`resultado`: `APROVADA`, `REJEITADA`, `TEXTO_MANTIDO`, `TEXTO_SUPRIMIDO` ou null): a
  aprovação informada pela Câmara; sem ela (destaques, votações de texto), a descrição ("Mantido o texto",
  "Suprimido o texto"...). Regra em `core.model.ResultadoVotacao`, repetida em SQL para o filtro
  (`ConsultaVotacoesAdapter.RESULTADO`); um teste de integração confere que as duas concordam.
- **Transações por etapa:** o registro em `controle.carga` usa transação própria (`REQUIRES_NEW`), para
  que uma falha fique registrada como `FALHOU`. Cada etapa de gravação (substituir os dados, recalcular
  resumos) é atômica, e a carga só vira `CONCLUIDA` depois de todas.
- **Uma carga por vez:** `SincronizacaoService` tem uma trava; uma segunda carga recebe 409.
- **Arquivo igual, carga pulada:** se o SHA-256 do arquivo baixado for igual ao da última carga
  concluída da mesma URL, nada é regravado. O arquivo bruto fica em disco (`nexopublico.arquivos.diretorio-bruto`),
  fora do banco, para reprocessar sem baixar de novo.
- **Disparo:** agendado (`AgendamentoCargas`, ligado por `NEXO_AGENDAMENTO=true`) ou manual
  (`/admin/cargas`, com autenticação).
- **Sob demanda:** quando alguém abre uma proposição que não está no banco, `BuscarProposicaoUsecase`
  registra o pedido em `controle.fila_sob_demanda` e a API responde 202 com `Retry-After`. O consumidor
  (`ProcessamentoFila`) busca a proposição na API da Câmara e grava, com uma carga `SOB_DEMANDA`.

### 4.3 Base para download

Ao fim de uma carga que gravou dados (`carregarAno`, `carregarDespesas`, `recalcularResumos`), dentro da mesma
trava, `SincronizacaoService` chama `GerarExportacoesUsecase` para o ano. Para cada conjunto
(`ConjuntoExportacao`), o `ExportacaoAdapter` executa `resources/exportacao/{conjunto}.sql` com
`COPY ... TO STDOUT`; o caso de uso comprime com gzip, calcula o SHA-256 do arquivo comprimido, publica por
rename atômico (`ArmazenamentoExportacaoDisco`), registra em `controle.exportacao` e só então apaga a versão
anterior. Uma falha num conjunto fica no log e mantém a versão anterior publicada; a carga não é desfeita.
O dicionário de cada conjunto fica ao lado do SQL (`{conjunto}.json`), e um teste confere que o cabeçalho do CSV
é igual às colunas do dicionário.

`DadosApi` serve o catálogo, o pacote de dados (Frictionless) e os arquivos. Os arquivos saem direto do disco
(`Resource`, com Range e ETag = SHA-256) e ficam fora do `CacheHttpFilter`, que guardaria o corpo inteiro em
memória. Detalhes em [`spec-circulacao.md`](spec-circulacao.md), F4.

---

## 5. Erros

As exceções nascem no `core` (ou no `application`) e são traduzidas em HTTP **só** no
`@RestControllerAdvice` de `presentation/validation`. O corpo segue o padrão Problem Details
(RFC 9457).

| Situação | Exceção | HTTP |
|---|---|---|
| Parâmetro inválido | `MethodArgumentNotValidException` / validação | 400 |
| Recurso inexistente no banco | `RecursoNaoEncontradoException` | 404 |
| Dado ainda sendo carregado (sob demanda) | `DadoEmCargaException` | 202, com `Retry-After` |
| Carga disparada com outra em andamento (`/admin`) | `CargaEmAndamentoException` | 409 |
| Limite de requisições | (filtro de rate limit) | 429, com `Retry-After` e `"limite": "requisicoes"` |
| Cota de um caso de uso (proposições pedidas à Câmara, downloads da base) | `LimiteExcedidoException` | 429, com `Retry-After` e `"limite": "cota"` |
| Consulta excedeu o tempo | `QueryTimeoutException`: o `timeout` da transação de leitura cancela o comando no banco | 503, com `Retry-After` |
| Dado de conta inválido (senha curta, vazada, e-mail malformado) | `DadoInvalidoException` | 400, com `erros` |
| Código de verificação errado, expirado ou esgotado | `CodigoInvalidoException` | 400 |
| E-mail ou senha incorretos; sessão inexistente ou expirada | `CredenciaisInvalidasException` | 401, mesma mensagem para conta inexistente |
| Envio de código acima do teto diário de e-mails ou com falha | `ServicoOcupadoException` (`CorreioConta`) | 503, com `Retry-After` |
| Chave de API inexistente ou revogada em `X-Nexo-Chave` | (filtro de rate limit) | 401; gasta uma ficha do IP |
| Item a seguir, relatório ou chave inexistente ou de outra conta | `RecursoNaoEncontradoException` | 404 |
| Erro inesperado | qualquer outra | 500, sem detalhes internos |

---

## 6. Checklist para um endpoint novo

1. Interface em `presentation/api` com rota e documentação.
2. `XRequest` com validação e `XResponse` em `presentation`.
3. `XFiltroDTO` e `XResultadoDTO` em `application/dto`.
4. `XMapper` em `presentation/mapping` (Request→DTO, DTO→Response).
5. Caso de uso em `application/usecases/cases/<funcionalidade>`, implementando `Usecase<E, S>`.
6. Método no service da funcionalidade, com transação.
7. Regras novas em `core/rule`, com teste unitário puro.
8. Porta em `core/port` (se ainda não existir) e adapter em `repository/adapter`.
9. Controller implementando a interface.
10. Testes: unitário do caso de uso (portas simuladas) e de integração do endpoint (subclasse de
    `IntegracaoTest`, seção 7).

---

## 7. Testes e execução local

Nada exige Docker nem internet, exceto os testes marcados como `camara`.

| Tipo | Como | Comando |
|---|---|---|
| Unitário | Regras do `core` e casos de uso com portas simuladas | `mvnw test` |
| Integração | Subclasses de `IntegracaoTest`: a aplicação inteira com MockMvc | `mvnw test` |
| API real da Câmara | `CamaraClientsTest` (`@Tag("camara")`, precisa de internet) | `mvnw test -Dgroups=camara -DexcludedGroups=` |

Os testes de integração rodam contra um **Postgres 18 de verdade, embutido** (`PostgresEmbutido`, binários
do zonky baixados pelo Maven, com `pg_trgm` e `unaccent`). Cada contexto do Spring ganha um banco novo, o
Flyway aplica as migrações e `CargaDeTeste` carrega uma base **fictícia**:

- cadastros, proposições, eventos e votações por SQL (`src/test/resources/fixtures/base.sql`);
- frentes e despesas pelo **caminho real de ingestão** (download, hash, `COPY`, scripts e resumos),
  baixando de `ServidorArquivosCamara`, um servidor HTTP local que serve `src/test/resources/arquivos-camara`
  no lugar dos servidores da Câmara.

Os testes de uma mesma configuração compartilham o contexto e o banco; por isso não alteram a base.

**App local sem Docker:** `mvnw spring-boot:test-run` sobe a aplicação com o Postgres embutido na porta
55432, com os dados guardados entre execuções em `%TEMP%/nexopublico/pgdata` (`$TMPDIR` fora do Windows).
Para carregar dados, defina `NEXO_ADMIN_PASSWORD` e chame `/admin/cargas` (cadastros, depois cada ano).
A documentação da API fica em `/swagger-ui.html`.

**Contas na execução local:** `docker compose up -d mailpit` sobe o Mailpit, um servidor SMTP de teste que
guarda os e-mails em vez de entregá-los; a caixa de entrada fica em http://localhost:18025, onde aparecem os
códigos de verificação. A aplicação precisa de:

| Variável | Valor local |
|---|---|
| `NEXO_CONTAS` | `true` |
| `NEXO_SEGREDO_CODIGOS` | qualquer texto com 32 caracteres ou mais (`openssl rand -hex 32`) |
| `NEXO_SITE_URL` | endereço do frontend local (ex.: `http://localhost:5173`) |
| `NEXO_SMTP_HOST` / `NEXO_SMTP_PORTA` | `localhost` / `1025` (`mailpit` / `1025` se o backend rodar em contêiner na mesma rede) |
| `NEXO_SMTP_AUTENTICAR` / `NEXO_SMTP_STARTTLS` | `false` / `false` |

O frontend precisa de `NEXO_CONTAS=true`, `NEXO_SITE_URL` (o próprio endereço, para a conferência de origem dos
formulários) e `NEXO_INTERNO_SENHA` igual à do backend. Requisitos legais das contas: `docs/conformidade-legal.md`.

Para ver um e-mail de alertas sem esperar a carga das 05:30: siga um item no site, recue as marcas dele no banco
(`UPDATE conta.seguimento SET marca_votacao = ..., criado_em = ...`) e chame `curl -u admin -X POST
http://localhost:8080/admin/alertas`. O e-mail aparece no Mailpit, com os cabeçalhos `List-Unsubscribe`.
