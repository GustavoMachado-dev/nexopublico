# Carga de dados (admin)

Guia operacional de como o administrador carrega e atualiza os dados da Câmara. A
arquitetura por trás disso está em [`arquitetura.md`](arquitetura.md); os passos de
produção, em [`../implantacao/README.md`](../implantacao/README.md), seção 6.

## Como funciona (o essencial)

- **O banco é a fonte, não um cache.** A API da Câmara só **alimenta o banco**. Uma
  pesquisa de visitante nunca chama a Câmara — lê só o que já foi carregado.
- **Duas famílias de carga:** os **cadastros** (deputados, partidos, órgãos, frentes —
  valem para toda a legislatura) e os **anos** (proposições, eventos, votações e despesas
  de um ano, mais os resumos).
- **Idempotente por hash.** Cada arquivo baixado é comparado por **SHA-256** com a última
  carga; se não mudou, a carga é pulada (`SEM_MUDANCAS`) e nada é regravado.
- **Uma carga por vez.** Se já houver uma em andamento, a nova recebe **409**
  (`CargaEmAndamentoException`). As chamadas são **síncronas**: respondem quando terminam.
- **Tudo fica registrado** em `controle.carga` (ver `GET /admin/cargas`).

## Jeito rápido: os scripts `carga`

Em [`../implantacao/`](../implantacao) há dois atalhos que leem a credencial do admin do
**próprio ambiente** (`NEXO_ADMIN_USER`, `NEXO_ADMIN_PASSWORD`, `NEXO_API_URL`) e disparam
carga, review e update sem montar requisições à mão:

| Ação | PowerShell (Windows/local) | Bash (servidor) |
|---|---|---|
| Revisar situação | `.\carga.ps1 status` | `./carga.sh status` |
| Carregar cadastros | `.\carga.ps1 cadastros 57` | `./carga.sh cadastros 57` |
| Carregar um ano | `.\carga.ps1 ano 2025` | `./carga.sh ano 2025` |
| Atualizar (forçar) | `.\carga.ps1 ano 2025 -Forcar` | `./carga.sh ano 2025 --forcar` |
| Recalcular resumos | `.\carga.ps1 resumos 2025` | `./carga.sh resumos 2025` |

```powershell
$env:NEXO_ADMIN_PASSWORD = 'uma-senha-local'   # a mesma com que o backend subiu
cd nexopublico-backend\implantacao
.\carga.ps1 cadastros 57
.\carga.ps1 ano 2025
.\carga.ps1 status
```

O restante deste guia detalha os endpoints por trás desses scripts, para quem prefere
chamá-los direto ou automatizar.

## Pelo site: painel `/painel`

O jeito sem terminal. O frontend tem uma área isolada em **`/painel`** (só o admin, com
senha própria) por onde se **enfileiram várias cargas** e se acompanha **cada etapa ao
vivo**. As cargas rodam uma de cada vez no servidor; o site usa a fila do backend
(`/admin/cargas/fila`, abaixo). Liga com `NEXO_PAINEL_SENHA` no frontend; detalhes em
`../../nexopublico-frontend/README.md`.

## 1. Ligar o `/admin`

Os endpoints de carga ficam sob `/admin`, protegidos por **HTTP Basic**. Sem senha,
**nenhum usuário é criado e `/admin` fica inacessível**. Defina a senha antes de subir o
backend:

| Variável | Papel | Padrão |
|---|---|---|
| `NEXO_ADMIN_USER` | usuário do Basic | `admin` |
| `NEXO_ADMIN_PASSWORD` | senha do Basic; **vazia = `/admin` desligado** | — |

```powershell
# desenvolvimento local (PowerShell), antes do ./mvnw spring-boot:run
$env:NEXO_ADMIN_PASSWORD = 'uma-senha-local'
.\mvnw spring-boot:run
```

Em produção, a senha vai no `.env` (ver implantação). O `/admin` **não** é exposto pelo
Caddy: só se alcança pelo próprio servidor (seção 5).

## 2. Endpoints

Todos sob `/admin/cargas`, todos exigem o Basic. `forcar=true` recarrega mesmo que o
arquivo não tenha mudado (ignora o SHA-256).

| Método e rota | O que carrega |
|---|---|
| `POST /admin/cargas/cadastros?legislatura={n}&forcar=false` | legislaturas, partidos, deputados (+histórico), órgãos (+composição), frentes (+membros) |
| `POST /admin/cargas/anos/{ano}?forcar=false` | proposições, eventos, votações e despesas do ano, e os resumos |
| `POST /admin/cargas/despesas/{ano}` | só as despesas da cota do ano |
| `POST /admin/cargas/resumos/{ano}` | recalcula só os resumos (presença, fidelidade, alinhamento, produção) |
| `POST /admin/cargas/exportacoes/{ano}` | regenera a base para download do ano (sem baixar dados) |
| `GET  /admin/cargas?limite=50` | situação das cargas recentes (de `controle.carga`) |

Para o painel, há uma **fila** em segundo plano: enfileira várias cargas, que rodam
**uma de cada vez**, cada uma acompanhando as suas **etapas ao vivo** (cada recurso).

| Método e rota | O que faz |
|---|---|
| `POST /admin/cargas/fila?tipo={cadastros\|ano\|proposicoes\|eventos\|votacoes\|despesas\|resumos}&valor={n}&forcar=false` | enfileira uma carga (**202**); `valor` é a legislatura (cadastros) ou o ano (demais). Os grupos `proposicoes`/`eventos`/`votacoes` carregam só aquele conjunto do ano (e recalculam os resumos) |
| `GET  /admin/cargas/fila` | estado da fila: em execução (com etapas), pendentes e terminadas |
| `DELETE /admin/cargas/fila/{id}` | cancela uma tarefa ainda **pendente** |
| `POST /admin/cargas/fila/limpar-historico` | limpa o histórico das terminadas (em memória) |

## 3. Primeira carga (banco vazio)

Ordem obrigatória: **cadastros primeiro, depois os anos** (do mais recente para o mais
antigo). As legislaturas em aberto hoje são **57, 56, 55**.

### PowerShell (Windows, desenvolvimento local)

```powershell
$cred = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes('admin:uma-senha-local')) }

# 1) Cadastros da legislatura atual (rápido, ~30 s)
Invoke-RestMethod -Method Post -Headers $cred -TimeoutSec 600 `
  'http://localhost:8080/admin/cargas/cadastros?legislatura=57'

# 2) Um ano de cada vez (o mais recente primeiro). Baixa bastante coisa; dê tempo.
Invoke-RestMethod -Method Post -Headers $cred -TimeoutSec 1800 `
  'http://localhost:8080/admin/cargas/anos/2025'

# Situação das cargas
Invoke-RestMethod -Headers $cred 'http://localhost:8080/admin/cargas'
```

### curl (Git Bash, Linux, servidor)

```sh
curl -u admin -X POST 'http://localhost:8080/admin/cargas/cadastros?legislatura=57' -m 600
curl -u admin -X POST  http://localhost:8080/admin/cargas/anos/2025 -m 1800
curl -u admin          http://localhost:8080/admin/cargas
```

> `curl -u admin` (sem a senha na linha) faz o curl **perguntar** a senha, sem deixá-la no
> histórico do shell. No PowerShell, o `curl` é apelido de `Invoke-WebRequest` e não aceita
> `-u`; use o `Invoke-RestMethod` acima.

Para um site utilizável bastam os **cadastros** (preenchem as listas de deputados, órgãos
e frentes) e **um ano** (preenche votações, proposições e gastos). Carregue mais anos
depois, um a um.

## 4. Ler o resultado

Cada carga devolve uma lista, um item por recurso:

```json
[
  { "recurso": "votacoes",  "referencia": 2025, "situacao": "CONCLUIDA",
    "linhasLidas": 13827, "linhasGravadas": 13803, "linhasIgnoradas": 0,
    "duracaoMs": 1200, "erro": null }
]
```

| Situação | Significa |
|---|---|
| `CONCLUIDA` | importado com sucesso |
| `SEM_MUDANCAS` | arquivo idêntico ao da última carga; nada foi regravado |
| `INDISPONIVEL` | o arquivo ainda não existe na Câmara (ex.: ano sem dados) |
| `RECUSADA` | não passou na validação (formato/sanidade); a carga foi **desfeita** e o banco não mudou — motivo em `erro` |
| `FALHOU` | erro inesperado durante a carga — motivo em `erro` |

Uma diferença entre `linhasLidas` e `linhasGravadas` é normal: linhas repetidas ou fora de
escopo são ignoradas.

## 5. Em produção (túnel SSH)

O `/admin` só responde a quem está no próprio servidor. Da sua máquina, abra um túnel e
dispare pelo `localhost`:

```sh
ssh -N -L 8080:localhost:8080 usuario@servidor      # deixe rodando num terminal
# noutro terminal, os mesmos comandos curl da seção 3
```

## 6. Atualização e manutenção

- **Recarregar um ano que não mudou de hash:** acrescente `?forcar=true`.
- **Só as despesas** (sem reprocessar votações/proposições): `POST /admin/cargas/despesas/{ano}`.
- **Recalcular resumos** após mudança de regra de cálculo: `POST /admin/cargas/resumos/{ano}`.
- **Cargas automáticas** (`NEXO_AGENDAMENTO=true`, horário de Brasília): todo dia às
  **05:30** o ano corrente; todo domingo às **04:00** os cadastros da legislatura atual.
  Desligadas por padrão em desenvolvimento.

## 7. Onde os arquivos ficam

Os arquivos baixados da Câmara (`bruto`, ~430 MB por ano) e a base para download
(`exportacao`) ficam **fora do banco**, para reprocessar sem baixar de novo:

| Ambiente | Variáveis | Padrão |
|---|---|---|
| Fora do Docker (Maven) | `NEXO_DIRETORIO_BRUTO`, `NEXO_DIRETORIO_EXPORTACAO` | `~/nexopublico-dados/{bruto,exportacao}` |
| Docker / produção | `NEXO_PASTA_BRUTO`, `NEXO_PASTA_EXPORTACAO` | volumes do Docker |

Apagar essas pastas não apaga o banco; só obriga a baixar de novo na próxima carga.
