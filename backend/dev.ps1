        <#
.SINOPSE
    Sobe o backend em desenvolvimento com as CONTAS de usuario LIGADAS.

.DESCRICAO
    Define as variaveis que o backend le (application.properties) e roda o Maven wrapper.
    Os valores aqui sao SO para desenvolvimento local -- nao sao segredos de producao.

    Em producao essas variaveis vem do ambiente/compose (ver implantacao/), nunca deste script.

    Mailpit (SMTP de teste) e o Postgres sobem junto pelo spring-boot-docker-compose: os
    codigos de verificacao chegam na caixa http://localhost:18025 (nada sai de verdade).

    Para subir o frontend com contas ligadas tambem, use o dev.ps1 do nexopublico-frontend:
    o NEXO_INTERNO_SENHA tem que ser o MESMO valor nos dois.
#>
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Garante o docker no PATH: o spring-boot-docker-compose roda "docker" no startup (sobe Postgres e Mailpit)
# e aborta se nao o encontrar. O Docker Desktop fica numa pasta por-usuario, fora do PATH do sistema.
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    $dockerBin = "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin"
    if (Test-Path "$dockerBin\docker.exe") { $env:PATH = "$dockerBin;$env:PATH" }
    else { Write-Warning "docker.exe nao encontrado em $dockerBin -- o backend pode falhar ao subir Postgres/Mailpit." }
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
