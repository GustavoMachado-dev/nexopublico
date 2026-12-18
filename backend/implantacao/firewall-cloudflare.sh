#!/bin/bash
# Porta 443 só para as faixas do Cloudflare, e o Caddy confiando nas mesmas faixas (README, seção 2).
# Instalado em /usr/local/sbin/nexo-firewall-cloudflare; roda ao subir o Docker e toda semana (unidades systemd).
#
# A porta publicada pelo Docker passa por DNAT e FORWARD, onde o ufw não alcança: a regra vai na cadeia DOCKER-USER.
# As regras do ufw para a 443 cobrem o que chega pelo INPUT.
set -e
DIR=/etc/nexo
# Trecho que o Caddyfile importa (trusted_proxies), na pasta de implantação do servidor.
TRECHO=${NEXO_TRECHO_CADDY:-/srv/nexopublico/nexopublico/backend/implantacao/cloudflare-ips.caddy}
mkdir -p "$DIR"

# Lista publicada pelo Cloudflare; sem acesso a ela, fica a última baixada.
for v in 4 6; do
  if curl -fsS --max-time 15 "https://www.cloudflare.com/ips-v$v" -o "$DIR/cf-v$v.tmp" && [ -s "$DIR/cf-v$v.tmp" ]; then
    sed -i -e '$a\' "$DIR/cf-v$v.tmp"
    mv "$DIR/cf-v$v.tmp" "$DIR/cf-v$v"
  else
    rm -f "$DIR/cf-v$v.tmp"
    [ -s "$DIR/cf-v$v" ] || { echo "sem lista do Cloudflare v$v" >&2; exit 1; }
  fi
done

# Cadeia NEXO-CF: as faixas voltam (RETURN), o resto da 443 é descartado.
aplicar() {
  local cmd=$1 lista=$2 iface=$3
  $cmd -n -L DOCKER-USER >/dev/null 2>&1 || return 0
  $cmd -N NEXO-CF 2>/dev/null || $cmd -F NEXO-CF
  while read -r faixa || [ -n "$faixa" ]; do
    [ -n "$faixa" ] && $cmd -A NEXO-CF -s "$faixa" -j RETURN
  done < "$lista"
  $cmd -A NEXO-CF -j DROP
  local regra=(-i "$iface" -p tcp -m conntrack --ctorigdstport 443 --ctdir ORIGINAL -j NEXO-CF)
  $cmd -C DOCKER-USER "${regra[@]}" 2>/dev/null || $cmd -I DOCKER-USER "${regra[@]}"
}

IF4=$(ip -4 route show default | awk '{print $5; exit}')
IF6=$(ip -6 route show default | awk '{print $5; exit}')
aplicar iptables "$DIR/cf-v4" "$IF4"
[ -n "$IF6" ] && aplicar ip6tables "$DIR/cf-v6" "$IF6"

cat "$DIR/cf-v4" "$DIR/cf-v6" | while read -r faixa || [ -n "$faixa" ]; do
  [ -n "$faixa" ] && ufw allow proto tcp from "$faixa" to any port 443 comment cloudflare >/dev/null
done

# O Caddy só lê CF-Connecting-IP de conexões destas faixas. Se a lista mudou, o trecho é reescrito no mesmo arquivo
# (o bind mount segue o mesmo inode) e o Caddy é reiniciado para lê-lo.
if [ -f "$TRECHO" ]; then
  novo="trusted_proxies static $(cat "$DIR/cf-v4" "$DIR/cf-v6" | grep -v '^$' | tr '\n' ' ' | sed 's/ $//')"
  if ! grep -qxF "$novo" "$TRECHO"; then
    { grep '^#' "$TRECHO"; echo "$novo"; } > "$TRECHO.tmp"
    cat "$TRECHO.tmp" > "$TRECHO"
    rm -f "$TRECHO.tmp"
    docker restart nexopublico-caddy-1 >/dev/null 2>&1 || true
    echo "faixas do Caddy atualizadas"
  fi
fi
echo "firewall Cloudflare aplicado"
