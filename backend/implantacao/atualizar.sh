#!/usr/bin/env bash
# Atualiza o site no servidor (README, seção 8): baixa os dois repositórios, reconstrói as imagens que mudaram, sobe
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

BACKEND=$(git rev-parse --show-toplevel)
frontend_rel=$(env_valor NEXO_FRONTEND_DIR)
FRONTEND=$(cd "${frontend_rel:-../../nexopublico-frontend}" && pwd)

backend_antes=$(git -C "$BACKEND" rev-parse HEAD)
frontend_antes=$(git -C "$FRONTEND" rev-parse HEAD)
git -C "$BACKEND" pull --ff-only
git -C "$FRONTEND" pull --ff-only
backend_depois=$(git -C "$BACKEND" rev-parse HEAD)
frontend_depois=$(git -C "$FRONTEND" rev-parse HEAD)

backend_mudou=false; frontend_mudou=false; caddy_mudou=false
[ "$backend_antes" != "$backend_depois" ] && backend_mudou=true
[ "$frontend_antes" != "$frontend_depois" ] && frontend_mudou=true
if $backend_mudou && ! git -C "$BACKEND" diff --quiet "$backend_antes" "$backend_depois" -- \
    implantacao/Caddyfile implantacao/cloudflare-ips.caddy; then
  caddy_mudou=true
fi

if ! $backend_mudou && ! $frontend_mudou && ! $forcar; then
  echo "nada novo nos repositórios"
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
