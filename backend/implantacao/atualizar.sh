#!/usr/bin/env bash
# Atualiza o site no servidor (README, seção 8): baixa o repositório, reconstrói as imagens que mudaram, sobe
# os contêineres, reinicia o Caddy se o Caddyfile mudou e limpa o cache do Cloudflare se o frontend mudou.
#
# Uso, como o usuário dono dos repositórios e do grupo docker:  ./atualizar.sh [--forcar]
#   --forcar  reconstrói e sobe mesmo sem commits novos
#
# O .env não é carregado com "source": valores com espaço ou < > quebrariam o shell. Só as variáveis usadas aqui são
# lidas, uma a uma.
set -euo pipefail

IMPLANTACAO=$(cd "$(dirname "$(readlink -f "$0")")" && pwd)
cd "$IMPLANTACAO"
[ -f .env ] || { echo "sem .env em $IMPLANTACAO" >&2; exit 1; }

forcar=false
[ "${1:-}" = "--forcar" ] && forcar=true

# Valor de uma variável do .env, sem aspas em volta. Vazio se ausente.
env_valor() {
  local v
  v=$(grep -E "^$1=" .env | tail -n 1 | cut -d= -f2- | tr -d '\r') || true
  v=${v#\"}; v=${v%\"}; v=${v#\'}; v=${v%\'}
  printf '%s' "$v"
}

REPO=$(git rev-parse --show-toplevel)
antes=$(git -C "$REPO" rev-parse HEAD)
git -C "$REPO" pull --ff-only
depois=$(git -C "$REPO" rev-parse HEAD)

# Pasta mudou entre os dois commits: o diff só olha o que veio no pull.
mudou() { [ "$antes" != "$depois" ] && ! git -C "$REPO" diff --quiet "$antes" "$depois" -- "$@"; }

backend_mudou=false; frontend_mudou=false; caddy_mudou=false
mudou backend && backend_mudou=true
mudou frontend && frontend_mudou=true
mudou backend/implantacao/Caddyfile backend/implantacao/cloudflare-ips.caddy && caddy_mudou=true

if ! $backend_mudou && ! $frontend_mudou && ! $forcar; then
  echo "nada novo no repositório"
  exit 0
fi

# Um build por vez: os dois juntos disputam os 2 núcleos e a memória com o site no ar.
if $backend_mudou || $forcar; then docker compose build backend; fi
if $frontend_mudou || $forcar; then docker compose build frontend; fi

# Recria só os serviços cuja imagem ou configuração mudou, e espera todos ficarem saudáveis.
docker compose up -d --wait --wait-timeout 300

# O Caddyfile é montado como arquivo: o Caddy só lê a versão nova ao reiniciar.
if $caddy_mudou; then
  docker compose restart caddy
fi

# As páginas guardadas no Cloudflare apontam para os arquivos JavaScript do build anterior, que deixaram de existir.
if $frontend_mudou || $forcar; then
  borda=$(env_valor NEXO_CACHE_BORDA)
  zona=$(env_valor NEXO_CLOUDFLARE_ZONA)
  token=$(env_valor NEXO_CLOUDFLARE_TOKEN)
  if [ "${borda:-0}" = "0" ]; then
    echo "cache na borda desligado (NEXO_CACHE_BORDA): nada a limpar"
  elif [ -z "$zona" ] || [ -z "$token" ]; then
    echo "NEXO_CLOUDFLARE_ZONA ou NEXO_CLOUDFLARE_TOKEN vazio no .env: limpe o cache do Cloudflare pelo painel" >&2
    exit 1
  else
    # O token vai por um descritor de arquivo, não pela linha de comando (visível em ps).
    resposta=$(curl -fsS --max-time 30 -X POST "https://api.cloudflare.com/client/v4/zones/$zona/purge_cache" \
      -H @<(printf 'Authorization: Bearer %s\n' "$token") -H "Content-Type: application/json" \
      --data '{"purge_everything":true}')
    if grep -Eq '"success": ?true' <<<"$resposta"; then
      echo "cache do Cloudflare limpo"
    else
      echo "o Cloudflare recusou a limpeza: $resposta" >&2
      exit 1
    fi
  fi
fi

docker compose ps
