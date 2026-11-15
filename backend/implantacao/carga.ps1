<#
.SINOPSE
    Dispara manualmente as cargas de dados do NexoPublico, como o admin configurado no env.

.DESCRICAO
    Usa a credencial do admin vinda do ambiente (as mesmas variaveis que o backend le):
      NEXO_ADMIN_USER      usuario do HTTP Basic de /admin        (padrao: admin)
      NEXO_ADMIN_PASSWORD  senha; obrigatoria (sem ela /admin fica inacessivel)
      NEXO_API_URL         base da API                            (padrao: http://localhost:8080)

    Carregar  -> cadastros | ano | despesas
    Revisar   -> status
    Atualizar -> qualquer carga com -Forcar (ignora o SHA-256) | resumos | exportacoes

.EXEMPLOS
    .\carga.ps1 status
    .\carga.ps1 cadastros 57
    .\carga.ps1 ano 2025
    .\carga.ps1 ano 2025 -Forcar
    .\carga.ps1 despesas 2024
    .\carga.ps1 resumos 2025
    $env:NEXO_API_URL='http://localhost:8080'; .\carga.ps1 ano 2026   # via tunel SSH, mesma porta
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidateSet('status','cadastros','ano','despesas','resumos','exportacoes')]
    [string]$Acao,

    # legislatura (cadastros), ano (ano/despesas/resumos/exportacoes) ou limite (status)
    [int]$Valor,

    [switch]$Forcar,

    [int]$TimeoutSec = 1800
)

$ErrorActionPreference = 'Stop'

$usuario = if ($env:NEXO_ADMIN_USER) { $env:NEXO_ADMIN_USER } else { 'admin' }
$senha   = $env:NEXO_ADMIN_PASSWORD
$base    = if ($env:NEXO_API_URL) { $env:NEXO_API_URL.TrimEnd('/') } else { 'http://localhost:8080' }

if ([string]::IsNullOrEmpty($senha)) {
    Write-Error "NEXO_ADMIN_PASSWORD nao esta definida. Defina a senha do admin no ambiente e tente de novo (ex.: `$env:NEXO_ADMIN_PASSWORD='...')."
    exit 1
}

$cabecalho = @{ Authorization = 'Basic ' + [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes("${usuario}:${senha}")) }
$forcarQS  = if ($Forcar) { 'true' } else { 'false' }

switch ($Acao) {
    'status'      { $metodo='Get';  $url = "$base/admin/cargas?limite=$(if($Valor -gt 0){$Valor}else{50})" }
    'cadastros'   { $metodo='Post'; $leg = if($Valor -gt 0){$Valor}else{57}; $url = "$base/admin/cargas/cadastros?legislatura=$leg&forcar=$forcarQS" }
    'ano'         { if($Valor -le 0){ Write-Error 'Informe o ano: .\carga.ps1 ano 2025'; exit 1 }; $metodo='Post'; $url = "$base/admin/cargas/anos/$Valor?forcar=$forcarQS" }
    'despesas'    { if($Valor -le 0){ Write-Error 'Informe o ano: .\carga.ps1 despesas 2025'; exit 1 }; $metodo='Post'; $url = "$base/admin/cargas/despesas/$Valor" }
    'resumos'     { if($Valor -le 0){ Write-Error 'Informe o ano: .\carga.ps1 resumos 2025'; exit 1 }; $metodo='Post'; $url = "$base/admin/cargas/resumos/$Valor" }
    'exportacoes' { if($Valor -le 0){ Write-Error 'Informe o ano: .\carga.ps1 exportacoes 2025'; exit 1 }; $metodo='Post'; $url = "$base/admin/cargas/exportacoes/$Valor" }
}

Write-Host "-> $metodo $url" -ForegroundColor Cyan
try {
    $resp = Invoke-RestMethod -Method $metodo -Headers $cabecalho -Uri $url -TimeoutSec $TimeoutSec
} catch {
    $cod = $_.Exception.Response.StatusCode.value__
    if     ($cod -eq 401) { Write-Error 'HTTP 401: credencial do admin invalida (confira NEXO_ADMIN_USER/NEXO_ADMIN_PASSWORD).' }
    elseif ($cod -eq 409) { Write-Error 'HTTP 409: ja existe uma carga em andamento. So uma por vez; tente de novo quando terminar.' }
    else                  { Write-Error "Falha: $($_.Exception.Message)" }
    exit 1
}

# Review: uma linha por recurso. As cargas (POST) trazem 'situacao'; o historico (GET) traz 'status'.
$itens = @($resp)
$campo = if ($itens.Count -gt 0) { @('situacao','status') | Where-Object { $itens[0].PSObject.Properties.Name -contains $_ } | Select-Object -First 1 }
if ($campo) {
    $itens | ForEach-Object {
        $sit = $_.$campo
        $cor = switch ($sit) { 'CONCLUIDA' {'Green'} 'SEM_MUDANCAS' {'DarkGray'} 'INDISPONIVEL' {'Yellow'} default {'Red'} }
        $ref = if ($_.referencia) { " [$($_.referencia)]" } else { '' }
        $msg = "{0,-14} {1,-24}{2} lidas={3} gravadas={4}" -f $sit, $_.recurso, $ref, $_.linhasLidas, $_.linhasGravadas
        if ($_.erro) { $msg += "  erro: $($_.erro)" }
        Write-Host $msg -ForegroundColor $cor
    }
} else {
    $resp | ConvertTo-Json -Depth 6
}
