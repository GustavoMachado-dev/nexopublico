# NexoPúblico — objetivo e arquitetura do backend

Este documento define **para que serve o projeto**, **o contrato de cada camada** e **como uma requisição
percorre a arquitetura**. Ele é a referência para escrever código novo: em caso de dúvida sobre onde algo
deve ficar, a resposta está aqui.

Documentos relacionados:

- [`camara-api-er.md`](camara-api-er.md): como a API da Câmara organiza os dados.
- `relatorio-api-camara-modelagem.pdf`: pesquisa da API e proposta de modelagem.
- `relatorio-filtros-e-metricas.pdf`: filtros e métricas que a aplicação oferece.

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
| Ingestão de dados em volume | Carga dos arquivos anuais + sincronização diária (Spring Batch) |
| Modelagem para consulta | Esquemas `controle` / `core` / `leitura`, chaves inteiras, partições, resumos |
| Processamento numérico | Matriz de votos em memória (proximidade, fidelidade, coesão) |
| API pública segura | Validação, limite de requisições, timeouts, paginação limitada |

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
    └── seguranca           Spring Security: /api público (GET), /admin com autenticação
```

> Os subpacotes de `core` e `repository` e os casos de uso por funcionalidade ainda não existem; esta é a
> estrutura-alvo. Os arquivos vazios em `usecases/contracts` (`IDeputadosUsecase` etc., um por seção da
> Câmara) são anteriores a esta decisão e devem ser substituídos pelo contrato genérico da seção 3.3.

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

Interface por funcionalidade com as rotas, os parâmetros e a documentação OpenAPI. Não tem lógica.

```java
@RequestMapping("/api/deputados")
public interface DeputadosApi {

    @Operation(summary = "Gastos da cota parlamentar de um deputado")
    @GetMapping("/{id}/gastos")
    GastosDeputadoResponse gastos(@PathVariable long id, @Valid GastosDeputadoRequest request);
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

#### infrastructure/camara

Já implementado: `CamaraConfig`, `CamaraHttpClient`, um client por seção da API e os DTOs `*Raw`. Só é
usado pelos casos de uso de **sincronização**.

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

### 4.2 Sincronização: cron ou sob demanda

Exemplo: sincronização diária das votações.

```mermaid
sequenceDiagram
    autonumber
    participant J as Agendador (cron)
    participant S as SincronizacaoService
    participant U as SincronizarVotacoesUsecase
    participant K as VotacoesClient (infrastructure/camara)
    participant M as VotacoesRawMapper
    participant P as Portas (repository/adapter)
    participant DB as Postgres

    J->>S: sincronizarVotacoes()
    S->>U: executar(recurso = votacoes)
    U->>P: syncEstado.ultimaData("votacoes")
    U->>P: cargas.iniciar(fonte = API, recurso = votacoes)
    P->>DB: INSERT controle.carga
    loop cada página / votação nova
        U->>K: listar(dataInicio, dataFim) / votos(id) / orientacoes(id)
        K-->>U: *Raw
        U->>M: toModelo(raw)
        M-->>U: Votacao, Voto, Orientacao (ids resolvidos)
        U->>P: votacoes.salvar(..., cargaId)
        P->>DB: INSERT/UPSERT core.votacao, core.voto, core.orientacao
    end
    U->>P: resumos.recalcular(periodo afetado)
    P->>DB: REFRESH/UPSERT leitura.*
    U->>P: cargas.concluir(...) e syncEstado.atualizar(...)
    P->>DB: UPDATE controle.carga, controle.sync_estado
```

Regras do fluxo de sincronização:

- Toda execução cria uma linha em `controle.carga` (fonte, recurso, origem, versão da API, versão do
  mapeamento, período, hash, contagens, status). As entidades raiz recebem `carga_id`.
- A conversão `Raw → modelo` resolve URIs e siglas para ids e normaliza tipos.
- Ao final, recalcula só os resumos do período afetado.
- **Transações por etapa:** o registro em `controle.carga` usa transação própria (`REQUIRES_NEW`), para
  que uma falha fique registrada como `FALHOU`. Cada etapa de gravação (substituir os dados, recalcular
  resumos) é atômica, e a carga só vira `CONCLUIDA` depois de todas. Uma carga por vez.
- **Arquivo igual, carga pulada:** se o SHA-256 do arquivo baixado for igual ao da última carga
  concluída do mesmo período, nada é regravado.
- **Sob demanda:** quando uma leitura precisa de algo que não está no banco (ex.: proposição antiga), o
  caso de uso de leitura registra o pedido em `controle.fila_sob_demanda` e responde que os dados estão
  sendo carregados. Um consumidor da fila executa o fluxo de sincronização para aquele item.

---

## 5. Erros

As exceções nascem no `core` (ou no `application`) e são traduzidas em HTTP **só** no
`@RestControllerAdvice` de `presentation/validation`. O corpo segue o padrão Problem Details
(RFC 9457).

| Situação | Exceção | HTTP |
|---|---|---|
| Parâmetro inválido | `MethodArgumentNotValidException` / validação | 400 |
| Recurso inexistente no banco | `RecursoNaoEncontradoException` | 404 |
| Dado ainda sendo carregado (sob demanda) | `DadoEmCargaException` | 202, com indicação para tentar de novo |
| Limite de requisições | (filtro de rate limit) | 429 |
| Consulta excedeu o tempo | timeout do banco | 503 |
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
10. Testes: unitário do caso de uso (portas simuladas) e de integração do endpoint.
