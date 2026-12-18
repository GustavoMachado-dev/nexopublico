#!/usr/bin/env bash
# Dispara manualmente as cargas de dados do NexoPublico, como o admin configurado no env.
#
# Credencial e base vindas do ambiente (as mesmas que o backend le):
#   NEXO_ADMIN_USER      usuario do HTTP Basic de /admin   (padrao: admin)
#   NEXO_ADMIN_PASSWORD  senha; obrigatoria
#   NEXO_API_URL         base da API                       (padrao: http://localhost:8080)
#
# Uso:
#   ./carga.sh status [limite]
#   ./carga.sh cadastros [legislatura=57] [--forcar]
#   ./carga.sh ano <ano> [--forcar]
#   ./carga.sh despesas <ano>
#   ./carga.sh resumos <ano>
#   ./carga.sh exportacoes <ano>
set -euo pipefail

usuario="${NEXO_ADMIN_USER:-admin}"
base="${NEXO_API_URL:-http://localhost:8080}"; base="${base%/}"
timeout="${NEXO_CARGA_TIMEOUT:-1800}"

if [ -z "${NEXO_ADMIN_PASSWORD:-}" ]; then
  echo "NEXO_ADMIN_PASSWORD nao esta definida. Exporte a senha do admin e tente de novo." >&2
  exit 1
fi

acao="${1:-}"; arg="${2:-}"; forcar="false"
for a in "$@"; do [ "$a" = "--forcar" ] && forcar="true"; done
[ "${arg:-}" = "--forcar" ] && arg=""

case "$acao" in
  status)      metodo=GET;  url="$base/admin/cargas?limite=${arg:-50}" ;;
  cadastros)   metodo=POST; url="$base/admin/cargas/cadastros?legislatura=${arg:-57}&forcar=$forcar" ;;
  ano)         [ -n "$arg" ] || { echo "Informe o ano: ./carga.sh ano 2025" >&2; exit 1; }
               metodo=POST; url="$base/admin/cargas/anos/$arg?forcar=$forcar" ;;
  despesas)    [ -n "$arg" ] || { echo "Informe o ano: ./carga.sh despesas 2025" >&2; exit 1; }
               metodo=POST; url="$base/admin/cargas/despesas/$arg" ;;
  resumos)     [ -n "$arg" ] || { echo "Informe o ano: ./carga.sh resumos 2025" >&2; exit 1; }
               metodo=POST; url="$base/admin/cargas/resumos/$arg" ;;
  exportacoes) [ -n "$arg" ] || { echo "Informe o ano: ./carga.sh exportacoes 2025" >&2; exit 1; }
               metodo=POST; url="$base/admin/cargas/exportacoes/$arg" ;;
  *) echo "Acao invalida. Use: status | cadastros | ano | despesas | resumos | exportacoes" >&2; exit 1 ;;
esac

echo "-> $metodo $url" >&2
http=$(curl -sS -u "$usuario:$NEXO_ADMIN_PASSWORD" -X "$metodo" -m "$timeout" \
            -o /tmp/carga.$$ -w '%{http_code}' "$url") || { echo "Falha na chamada." >&2; exit 1; }

case "$http" in
  200) if command -v jq >/dev/null 2>&1; then jq -r 'if type=="array" then .[] else . end
            | "\(.situacao // "-")\t\(.recurso // "-")\t\(.referencia // "")\tlidas=\(.linhasLidas // 0) gravadas=\(.linhasGravadas // 0)\(if .erro then "  erro: "+.erro else "" end)"' /tmp/carga.$$
       else cat /tmp/carga.$$; echo; fi ;;
  401) echo "HTTP 401: credencial do admin invalida (NEXO_ADMIN_USER/NEXO_ADMIN_PASSWORD)." >&2 ;;
  409) echo "HTTP 409: ja existe uma carga em andamento. So uma por vez." >&2 ;;
  *)   echo "HTTP $http"; cat /tmp/carga.$$; echo ;;
esac
rm -f /tmp/carga.$$
[ "$http" = "200" ]
