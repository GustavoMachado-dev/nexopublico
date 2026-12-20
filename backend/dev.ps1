<#
.SYNOPSIS
    Runs the backend in development with user ACCOUNTS ENABLED.

.DESCRIPTION
    Sets the variables the backend reads (application.properties) and runs the Maven wrapper.
    The values here are ONLY for local development -- they are not production secrets.

    In production these variables come from the environment/compose (see implantacao/), never from this script.

    Mailpit (test SMTP) and Postgres start along with it through spring-boot-docker-compose: the
    verification codes arrive in the inbox at http://localhost:18025 (nothing is really sent).
    If Docker Desktop is stopped, it starts it and waits for the daemon before running Maven.

    To run the frontend with accounts enabled too, use frontend/dev.ps1:
    NEXO_INTERNO_SENHA must be the SAME value in both.
#>
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# An installed client does not mean the daemon is ready to start Postgres/Mailpit.
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    $dockerBins = @(
        "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin"
        "$env:ProgramFiles\Docker\Docker\resources\bin"
    )
    $dockerBin = $dockerBins | Where-Object { Test-Path -LiteralPath "$_\docker.exe" } | Select-Object -First 1
    if (-not $dockerBin) {
        throw 'docker.exe not found. Install Docker Desktop and run this script again.'
    }
    $env:PATH = "$dockerBin;$env:PATH"
}

function Test-DockerReady {
    # Windows PowerShell 5.1 treats stderr of native programs as an error: here the failure
    # is expected while Desktop starts. The decision comes from the exit code, not stdout.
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
        throw 'Docker is installed, but the daemon does not respond. Start your Docker service and check docker info.'
    }
    if (-not (Get-Process -Name 'Docker Desktop' -ErrorAction SilentlyContinue)) {
        Write-Host 'Starting Docker Desktop...' -ForegroundColor Cyan
        Start-Process -FilePath $dockerDesktop -WindowStyle Hidden
    }
    Write-Host 'Waiting for the Docker daemon (up to 120 seconds)...' -ForegroundColor Cyan
    $dockerWait = [System.Diagnostics.Stopwatch]::StartNew()
    while (-not (Test-DockerReady)) {
        if ($dockerWait.Elapsed.TotalSeconds -ge 120) {
            throw 'The Docker daemon did not become ready. Open Docker Desktop, check the Linux engine and run docker info to diagnose. Then run .\dev.ps1 again.'
        }
        Start-Sleep -Seconds 2
    }
}

& docker compose version
if ($LASTEXITCODE -ne 0) {
    throw 'Docker Compose is unavailable. Enable Compose in Docker Desktop before starting the backend.'
}

# Accounts on.
$env:NEXO_CONTAS = 'true'
# HMAC secret of the codes (>= 32 characters; without it, with accounts on, the app does not start).
$env:NEXO_SEGREDO_CODIGOS = 'nexopublico-local-dev-segredo-codigos-0123456789'
# /interno credential: the site's server calls the backend with it. It must match the frontend.
$env:NEXO_INTERNO_SENHA = 'interno-local-dev'

# Code e-mails -> Mailpit (started by compose.yaml). Inbox: http://localhost:18025
$env:NEXO_SMTP_HOST = 'localhost'
$env:NEXO_SMTP_PORTA = '1025'
$env:NEXO_SMTP_AUTENTICAR = 'false'
$env:NEXO_SMTP_STARTTLS = 'false'

# E-mail links point to the frontend dev server (Vite's default port).
$env:NEXO_SITE_URL = 'http://localhost:5173'

# Pwned Passwords off ONLY in development: the external API (api.pwnedpasswords.com) is slow from this network and
# its 3 s timeout would add up to 3 s to every sign-up/password change. In production it stays on (default true).
$env:NEXO_VERIFICAR_SENHA_VAZADA = 'false'

Write-Host 'Backend with ACCOUNTS on.' -ForegroundColor Green
Write-Host 'Verification codes (sign-up, recovery): http://localhost:18025' -ForegroundColor Cyan
.\mvnw.cmd spring-boot:run
