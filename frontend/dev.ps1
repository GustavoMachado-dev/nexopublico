<#
.SINOPSE
    Sobe o frontend em desenvolvimento com as paginas de CONTA LIGADAS.

.DESCRICAO
    Define as variaveis que o servidor do site le (app/lib/config.server.ts) e roda o dev server.
    Valores SO para desenvolvimento local -- nao sao segredos de producao.

    Requer o backend tambem com contas ligadas (nexopublico-backend/dev.ps1): o site e um BFF
    que chama /interno/conta/* do backend com a credencial interna. Por isso o NEXO_INTERNO_SENHA
    tem que ser o MESMO valor nos dois scripts.

    A UI de conta (entrar, cadastro, menu, botao Seguir) so aparece com NEXO_CONTAS=true.
#>
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Liga as paginas de conta (/entrar, /cadastro, /conta...).
$env:NEXO_CONTAS = 'true'
# Credencial /interno: tem que ser o MESMO valor do backend (nexopublico-backend/dev.ps1).
$env:NEXO_INTERNO_SENHA = 'interno-local-dev'

Write-Host 'Frontend com CONTAS ligadas. Suba tambem o backend (nexopublico-backend\dev.ps1).' -ForegroundColor Green
npm run dev
