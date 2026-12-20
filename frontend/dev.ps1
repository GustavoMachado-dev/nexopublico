<#
.SYNOPSIS
    Runs the frontend in development with the ACCOUNT pages ENABLED.

.DESCRIPTION
    Sets the variables the site's server reads (app/lib/config.server.ts) and runs the dev server.
    Values ONLY for local development -- they are not production secrets.

    Requires the backend with accounts enabled too (backend/dev.ps1): the site is a BFF
    that calls the backend's /interno/conta/* with the internal credential. That is why NEXO_INTERNO_SENHA
    must be the SAME value in both scripts.

    The account UI (sign in, sign up, menu, Follow button) only appears with NEXO_CONTAS=true.
#>
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Turns on the account pages (/entrar, /cadastro, /conta...).
$env:NEXO_CONTAS = 'true'
# /interno credential: must be the SAME value as in the backend (backend/dev.ps1).
$env:NEXO_INTERNO_SENHA = 'interno-local-dev'

Write-Host 'Frontend with ACCOUNTS on. Start the backend too (backend\dev.ps1).' -ForegroundColor Green
npm run dev
