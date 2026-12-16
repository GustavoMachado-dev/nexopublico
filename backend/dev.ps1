<#
.SINOPSE
    Sobe o backend em desenvolvimento com as CONTAS de usuario LIGADAS.

.DESCRICAO
    Define as variaveis que o backend le (application.properties) e roda o Maven wrapper.
    Os valores aqui sao SO para desenvolvimento local -- nao sao segredos de producao.

    Em producao essas variaveis vem do ambiente/compose (ver implantacao/), nunca deste script.

    Mailpit (SMTP de teste) e o Postgres sobem junto pelo spring-boot-docker-compose: os
    codigos de verificacao chegam na caixa http://localhost:18025 (nada sai de verdade).
    Se o Docker Desktop estiver parado, inicia-o e aguarda o daemon antes de rodar o Maven.

    Para subir o frontend com contas ligadas tambem, use o dev.ps1 do nexopublico-frontend:
    o NEXO_INTERNO_SENHA tem que ser o MESMO valor nos dois.
#>
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# O cliente instalado nao garante que o daemon esteja pronto para subir Postgres/Mailpit.
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    $dockerBins = @(
        "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin"
        "$env:ProgramFiles\Docker\Docker\resources\bin"
    )
    $dockerBin = $dockerBins | Where-Object { Test-Path -LiteralPath "$_\docker.exe" } | Select-Object -First 1
    if (-not $dockerBin) {
        throw 'docker.exe nao encontrado. Instale o Docker Desktop e execute este script novamente.'
    }
    $env:PATH = "$dockerBin;$env:PATH"
}

function Test-DockerReady {
    # Windows PowerShell 5.1 trata stderr de programas nativos como erro: aqui a falha
    # e esperada enquanto o Desktop inicia. A decisao vem do exit code, nao do stdout.
    $ErrorActionPreference = 'Continue'
    & docker info --format '{{.ServerVersion}}' *> $null
    return ($LASTEXITCODE -eq 0)
}

if (-not (Test-DockerReady)) {
    $dockerDesktops = @(
        "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe"
        "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe"
    )
    $dockerDesktop = $dockerDesktops | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
    if (-not $dockerDesktop) {
        throw 'Docker instalado, mas o daemon nao responde. Inicie seu servico Docker e confira docker info.'
    }
    if (-not (Get-Process -Name 'Docker Desktop' -ErrorAction SilentlyContinue)) {
        Write-Host 'Iniciando Docker Desktop...' -ForegroundColor Cyan
        Start-Process -FilePath $dockerDesktop -WindowStyle Hidden
    }
    Write-Host 'Aguardando o daemon Docker (ate 120 segundos)...' -ForegroundColor Cyan
    $dockerWait = [System.Diagnostics.Stopwatch]::StartNew()
    while (-not (Test-DockerReady)) {
        if ($dockerWait.Elapsed.TotalSeconds -ge 120) {
            throw 'O daemon Docker nao ficou pronto. Abra o Docker Desktop, confira o engine Linux e execute docker info para diagnosticar. Depois rode .\dev.ps1 novamente.'
        }
        Start-Sleep -Seconds 2
    }
}

& docker compose version
if ($LASTEXITCODE -ne 0) {
    throw 'Docker Compose indisponivel. Habilite o Compose no Docker Desktop antes de iniciar o backend.'
}

# Contas ligadas.
$env:NEXO_CONTAS = 'true'
# Segredo do HMAC dos codigos (>= 32 caracteres; sem ele, com contas ligadas, o app nao sobe).
$env:NEXO_SEGREDO_CODIGOS = 'nexopublico-local-dev-segredo-codigos-0123456789'
# Credencial /interno: o servidor do site chama o backend com ela. Tem que bater com o frontend.
$env:NEXO_INTERNO_SENHA = 'interno-local-dev'

# E-mail dos codigos -> Mailpit (sobe junto via compose.yaml). Caixa de entrada: http://localhost:18025
$env:NEXO_SMTP_HOST = 'localhost'
$env:NEXO_SMTP_PORTA = '1025'
$env:NEXO_SMTP_AUTENTICAR = 'false'
$env:NEXO_SMTP_STARTTLS = 'false'

# Link dos e-mails aponta para o dev server do frontend (porta padrao do Vite).
$env:NEXO_SITE_URL = 'http://localhost:5173'

# Pwned Passwords desligado SO no dev: a API externa (api.pwnedpasswords.com) e lenta desta rede e o
# timeout de 3s somaria ate 3s a cada cadastro/troca de senha. Em producao fica ligada (padrao true).
$env:NEXO_VERIFICAR_SENHA_VAZADA = 'false'

Write-Host 'Backend com CONTAS ligadas.' -ForegroundColor Green
Write-Host 'Codigos de verificacao (cadastro, recuperacao): http://localhost:18025' -ForegroundColor Cyan
.\mvnw.cmd spring-boot:run
