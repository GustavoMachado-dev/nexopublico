# NexoDoc — padrão de comentários e documentação em código

Padrão único do NexoPúblico para comentários no frontend (TypeScript, perfil do TSDoc) e no backend (Java,
Javadoc). As regras marcadas como verificadas são conferidas por ferramenta: no frontend pelo plugin local
`tools/eslint-plugin-nexodoc.mjs` (`npm run lint`), no backend por `DocumentationConventionTest` (`./mvnw test`).

Onde cada regra do frontend vale:

| Regras                                           | Arquivos                                                         |
| ------------------------------------------------ | ---------------------------------------------------------------- |
| Forma e posição dos comentários, tags válidas    | Todo `.ts`, `.tsx`, `.js` e `.mjs` do frontend, testes inclusive |
| Doc de módulo, exports documentados, `@endpoint` | `app/` (exceto `*.test.ts(x)`)                                   |

## 1. Só duas formas de comentário

| Forma      | Onde fica                                                                 | Para quê                                                                       |
| ---------- | ------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| `/** … */` | Na(s) linha(s) **imediatamente acima** da declaração, sem linha em branco | Documentar: módulo, tipo, interface, classe, função, método, constante, membro |
| `// …`     | Na(s) linha(s) **imediatamente acima** do trecho que explica              | Explicar uma decisão de implementação: o porquê de um passo, não o quê         |

Não existem:

- comentário no fim de uma linha de código (`x = 1; // …`);
- bloco `/* … */` (exceto `{/* … */}` em JSX, que não tem comentário de linha: sozinho na linha, acima do
  elemento);
- doc solto, separado da declaração por linha em branco, ou dois docs seguidos;
- doc acima de algo que não é declaração (use `//`) ou sem nada abaixo.

```ts
/** Renders running at the same time (resvg is CPU-bound). */
const renders = singleton("image.renders", () => new Semaphore(CONCURRENT));

function read(key: string) {
  try {
    return JSON.parse(sessionStorage.getItem(key) ?? "null");
  } catch {
    // sessionStorage blocked (private mode) or corrupted entry
    return null;
  }
}
```

Diretivas de ferramenta (`eslint-…`, `global`, `@ts-…`, `prettier-ignore`) seguem a sintaxe da própria ferramenta e
ficam fora dessas regras. Um doc comment pode ficar acima de uma diretiva, que fica entre ele e a declaração.

## 2. Estrutura de um doc comment

```ts
/**
 * Resumo em uma frase, terminada em ponto.
 *
 * Descrição opcional: o porquê, restrições, o que não é óbvio pelos tipos.
 *
 * @param name - Descrição.
 * @returns Descrição.
 */
```

- **Resumo** obrigatório (verificado no doc de módulo e nas declarações exportadas). É o que o editor mostra no
  _hover_. Funções começam por verbo ("Counts…", "Lists…") ou descrevem o resultado ("Page of deputies…"); tipos e
  constantes, por substantivo.
- **Não repetir os tipos**: o TypeScript já os declara. `@param` existe para o que o tipo não diz (unidade,
  origem, efeito de `null`).
- Doc de uma linha quando só há resumo: `/** Resumo. */`.

## 3. Doc de módulo

Todo arquivo de `app/` (exceto testes) abre com o doc do módulo, antes dos imports:

```ts
/**
 * Resumo da responsabilidade do módulo.
 *
 * @module ~/server/parties.server
 * @layer application
 */
```

| Tag       | Regra verificada                                                                                                                                                                                                                                                                                      |
| --------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@module` | Igual ao caminho de import do arquivo (`~/` + caminho sem extensão). Corrigida automaticamente pelo `--fix`                                                                                                                                                                                           |
| `@layer`  | Coerente com a pasta: `core/` → `core`; `infra/` → `infra`; `server/` → `application`; `types/` → `contract`; `routes/`, `resources/`, `redirects/`, `components/`, `root.tsx` e `routes.ts` → `presentation`; `lib/` → `shared`, `application`, `infra` ou `presentation`; qualquer outro → `shared` |
| `@route`  | Obrigatória nos módulos de `routes/`, `resources/` e `redirects/` registrados em `app/routes.ts`: ao menos uma, e cada valor precisa ser uma URL que `app/routes.ts` associa ao módulo (ex.: `/deputados/:id`)                                                                                        |

Nos módulos de `routes/`, `resources/`, `redirects/` e em `root.tsx`, os exports de convenção do React Router
(`loader`, `action`, `clientLoader`, `clientAction`, `meta`, `links`, `headers`, `handle`, `middleware`,
`shouldRevalidate`, `ErrorBoundary`, `HydrateFallback`, `Layout` e o componente `default`) não precisam de doc
próprio: o doc do módulo documenta a página. `app/routes.ts` não exige doc nos exports.

## 4. Tags

Só estas tags são aceitas (qualquer outra é erro), na ordem canônica verificada pelo lint: `@remarks` → `@typeParam` →
`@param` → `@returns` → `@throws` → `@endpoint` → `@env` → `@concurrency` → `@sideEffects` → `@privacy` →
`@defaultValue` → `@example` → `@see` → `@deprecated` → `@privateRemarks` → `@module` → `@layer` → `@route`.

### 4.1 Tags do TSDoc

| Tag               | Uso                                                 | Verificação                                    |
| ----------------- | --------------------------------------------------- | ---------------------------------------------- |
| `@param x - …`    | Parâmetro (ou propriedade desestruturada das props) | Nome existe na função; formato com hífen (fix) |
| `@typeParam T -`  | Parâmetro de tipo                                   | Formato com hífen (fix)                        |
| `@returns`        | O que volta, quando não é óbvio pelo tipo           | —                                              |
| `@throws`         | Erro lançado e em que condição                      | —                                              |
| `@remarks`        | Justificativa de projeto, alternativas descartadas  | —                                              |
| `@example`        | Uso                                                 | —                                              |
| `@see`            | Referência (módulo, documento, `{@link}`)           | —                                              |
| `@defaultValue`   | Valor padrão de uma opção                           | —                                              |
| `@deprecated`     | O que usar no lugar                                 | —                                              |
| `@privateRemarks` | Nota interna, fora da documentação gerada           | —                                              |

### 4.2 Tags semânticas do NexoDoc

São o que torna o padrão mais estruturado que o Javadoc clássico: dizem _o que o código faz no sistema_, e as que
podem ser conferidas com o código são conferidas.

| Tag                             | Significado                                                        | Verificação                                                                                                                                                                                                                    |
| ------------------------------- | ------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `@endpoint MÉTODO /p`           | Endpoint do backend que a função chama (parâmetros como `{id}`)    | Formato `GET`, `POST`, `PUT`, `PATCH` ou `DELETE` + caminho. Obrigatória nas funções de topo de `server/` e `lib/` que chamam o `backend`; o caminho precisa existir no corpo da função, terminando onde o documentado termina |
| `@env NOME`                     | Variável de ambiente que o código lê                               | —                                                                                                                                                                                                                              |
| `@concurrency …`                | Comportamento sob chamadas simultâneas (limites, compartilhamento) | —                                                                                                                                                                                                                              |
| `@sideEffects …`                | Efeitos além do retorno (rede, estado global, log)                 | —                                                                                                                                                                                                                              |
| `@privacy …`                    | Dados pessoais tratados e o que acontece com eles                  | —                                                                                                                                                                                                                              |
| `@layer` · `@route` · `@module` | Identidade do módulo (Seção 3)                                     | Só no doc do módulo                                                                                                                                                                                                            |

Exemplo:

```ts
/**
 * A deputy's profile, metrics and medians of the term.
 *
 * @param caller - The visitor's request.
 * @param id - Deputy id (the Chamber's).
 * @param term - Legislative term.
 * @endpoint GET /api/deputados/{id}
 */
export function fetchDeputy(caller: Caller, id: number, term?: number | null) {
  return backend.get<Profile>(caller, `/api/deputados/${id}`, { legislatura: term });
}
```

## 5. O que precisa de doc

| Elemento                                          | Exigência                                                    |
| ------------------------------------------------- | ------------------------------------------------------------ |
| Módulo (`app/`, exceto testes)                    | Doc de módulo com `@module`, `@layer` (e `@route` nas rotas) |
| Declaração exportada (`app/`)                     | Doc com resumo                                               |
| Função de `server/` ou `lib/` que chama o backend | `@endpoint` de cada chamada                                  |
| Declaração interna, membro de interface           | Quando o nome e o tipo não bastam                            |
| Passo de implementação não óbvio                  | `//` na linha de cima                                        |

## 6. Backend (Java)

As mesmas duas formas: `//` acima do código e `/** */` acima da declaração. Sem comentário no fim da linha e sem
`/* */`. Todo tipo de topo (classe, interface, record, enum, anotação) tem Javadoc. Tags do Javadoc padrão, com o
mesmo significado:

| TSDoc (frontend)  | Javadoc (backend)                                                                    |
| ----------------- | ------------------------------------------------------------------------------------ |
| `@param x - …`    | `@param x …`                                                                         |
| `@returns`        | `@return`                                                                            |
| `@throws`         | `@throws Tipo …`                                                                     |
| `@remarks`        | `@implNote` (decisão de implementação)                                               |
| `@see`, `{@link}` | `@see`, `{@link}`                                                                    |
| `@concurrency`    | parágrafo "Thread safety:" na descrição                                              |
| `@deprecated`     | `@deprecated` + `@Deprecated`                                                        |
| `@endpoint`       | `@api [METHOD :: GET] /caminho` nos DTOs `Raw` da Câmara (endpoint da API da Câmara) |

`DocumentationConventionTest` verifica:

- em `src/main/java` e `src/test/java` (exceto `package-info.java`): nenhum comentário no fim de uma linha de
  código e nenhum bloco `/* */`. Literais de texto, de caractere e text blocks são ignorados;
- em `src/main/java`: o primeiro tipo de topo de cada arquivo tem um Javadoc logo acima, depois das anotações.

A posição dos demais Javadocs e as tags seguem o padrão por revisão.

## 7. Como corrigir

- `npm run lint -- --fix` resolve sozinho a posição dos comentários (fim de linha → linha de cima), blocos
  `/* */` sozinhos na linha (→ `//`, ou `/** */` quando há uma declaração logo abaixo), docs separados da
  declaração, doc acima de algo que não é declaração (→ `//`), o formato de `@param`/`@typeParam` e o valor de
  `@module` (quando a tag existe).
- O resumo, `@layer`, `@route` e `@endpoint` são escritos por quem escreve o código: o lint diz o que falta e o que
  está desatualizado.
