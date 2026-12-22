# Implantação

Um servidor (VPS) com Docker Compose, atrás do Cloudflare:

```
visitante → Cloudflare → Caddy (443) ─┬→ frontend (páginas) ─→ backend ─→ Postgres
                                      └→ backend (/api, /swagger-ui.html, /v3/api-docs)
```

- Só o Caddy tem porta pública, e o firewall só aceita conexões do Cloudflare nela. `/admin`, `/interno` e `/actuator` não passam pelo Caddy, que responde 404. As cargas manuais usam um túnel SSH (seção 6).
- `compose.yaml`, `Caddyfile` e `.env.exemplo` explicam nos comentários cada escolha (memória, cabeçalhos, CSP, faixas do Cloudflare). Este guia traz só os passos.

## 1. Servidor do zero

Servidor de referência: VPS KVM x86 com 2 vCPU, 4 GB de RAM e 60 GB NVMe, Ubuntu 24.04. Com os anos de 2008 a 2026 carregados (dezembro de 2026), o disco usado fica em cerca de 16 GB (banco, arquivos da Câmara e imagens Docker).

Na ordem. O passo 1 roda como root (console do provedor ou primeiro acesso SSH); os demais, como `nexo`.

1. Usuário `nexo`, com sudo e a sua chave SSH (sem chave em `/root/.ssh`, troque a última linha por `ssh-copy-id nexo@<IP>` na sua máquina).

```sh
adduser nexo && usermod -aG sudo nexo
install -d -m 700 -o nexo -g nexo /home/nexo/.ssh
install -m 600 -o nexo -g nexo /root/.ssh/authorized_keys /home/nexo/.ssh/
```

2. Num segundo terminal, entre como `nexo` e confirme o `sudo`. Só então desligue a senha e o root no SSH. O prefixo `10-` faz o arquivo valer antes do `50-cloud-init.conf` da imagem:

```sh
printf 'PermitRootLogin no\nPasswordAuthentication no\nKbdInteractiveAuthentication no\n' | sudo tee /etc/ssh/sshd_config.d/10-nexo.conf
sudo sshd -t && sudo systemctl reload ssh
```

3. Firewall: libere a 22 **antes** de ligar o `ufw`, ou a sessão cai: `sudo ufw default deny incoming && sudo ufw allow 22/tcp && sudo ufw enable`. A 443 entra na seção 2.

4. fail2ban, com banimento de 1 dia e `recidive` para quem volta:

```sh
sudo apt-get install -y fail2ban
printf '[DEFAULT]\nbantime = 1d\n\n[sshd]\nenabled = true\nmode = normal\n\n[recidive]\nenabled = true\n' | sudo tee /etc/fail2ban/jail.local
sudo systemctl restart fail2ban
```

Tentativas de SSH com falha a partir do seu IP também banem você. Para desfazer, pelo console do provedor: `sudo fail2ban-client set sshd unbanip <seu IP>`.

5. Swap de 2 GB, usado só em pico (`swappiness` 10):

```sh
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
echo 'vm.swappiness=10' | sudo tee /etc/sysctl.d/99-nexo.conf && sudo sysctl --system
```

6. Atualizações automáticas de segurança: `sudo apt-get install -y unattended-upgrades && sudo dpkg-reconfigure -plow unattended-upgrades`.
7. IPv6: se `ping -6 -c1 cloudflare.com` falha porque o gateway do provedor fica fora do prefixo do servidor, acrescente `on-link: true` à rota `to: default` com o gateway IPv6 em `/etc/netplan/*.yaml` e aplique com `sudo netplan try`. O script do firewall usa essa rota para achar a interface.
8. Docker Engine e plugin Compose pelo repositório oficial (https://docs.docker.com/engine/install/ubuntu/). Depois, `sudo usermod -aG docker nexo` e entre de novo.
9. Código: um repositório bare no servidor, que recebe o push da máquina de desenvolvimento, e uma cópia de trabalho dele (o monorepo, com `backend/` e `frontend/`). O `-b main` faz o clone abrir a branch enviada; sem ele, o Git do Ubuntu cria o repositório com `master` e o clone sai vazio.

```sh
sudo install -d -o nexo -g nexo /srv/nexopublico && cd /srv/nexopublico
git init --bare -b main git/nexopublico.git
# na sua máquina, na pasta do monorepo:
#   git remote add servidor nexo@<servidor>:/srv/nexopublico/git/nexopublico.git
#   git push servidor main
git clone git/nexopublico.git nexopublico
```

O compose fica em `nexopublico/backend/implantacao` e acha o frontend em `../../frontend`; com outra estrutura, defina `NEXO_FRONTEND_DIR` no `.env`. Os comandos das seções seguintes rodam em `/srv/nexopublico/nexopublico/backend/implantacao`, salvo indicação.

## 2. Firewall

A porta 443 aceita só as faixas do Cloudflare: ninguém contorna o cache e o limite do Cloudflare chamando o servidor direto. Portas publicadas pelo Docker não passam pelas regras do `ufw`, por isso `firewall-cloudflare.sh` monta a cadeia `NEXO-CF` (chamada pela `DOCKER-USER`) além das regras do `ufw`. O script também mantém `cloudflare-ips.caddy`, as faixas em que o Caddy confia para ler `CF-Connecting-IP`, e reinicia o Caddy quando a lista muda. Instale-o para rodar ao subir o Docker e toda semana:

```sh
cd /srv/nexopublico/nexopublico/backend/implantacao
sudo install -m 755 firewall-cloudflare.sh /usr/local/sbin/nexo-firewall-cloudflare
printf '[Unit]\nDescription=Porta 443 apenas para o Cloudflare\nAfter=docker.service network-online.target\nWants=network-online.target\nPartOf=docker.service\n\n[Service]\nType=oneshot\nRemainAfterExit=yes\nExecStart=/usr/local/sbin/nexo-firewall-cloudflare\n\n[Install]\nWantedBy=multi-user.target docker.service\n' | sudo tee /etc/systemd/system/nexo-firewall-cloudflare.service
printf '[Unit]\nDescription=Atualiza as faixas do Cloudflare\n\n[Timer]\nOnCalendar=weekly\nRandomizedDelaySec=1h\nPersistent=true\n\n[Install]\nWantedBy=timers.target\n' | sudo tee /etc/systemd/system/nexo-firewall-cloudflare.timer
sudo systemctl daemon-reload
sudo systemctl enable --now nexo-firewall-cloudflare.service nexo-firewall-cloudflare.timer
```

Confira com `sudo iptables -n -L NEXO-CF`: uma linha `RETURN` por faixa e, por último, `DROP`. A porta 8080 do backend fica no loopback e não precisa de regra.

## 3. Cloudflare

**DNS.** Registro `A` do domínio para o IPv4 do servidor e `CNAME` de `www` para o domínio, os dois com proxy (nuvem laranja). Sem `AAAA`: a 443 só é publicada em IPv4 (`compose.yaml` explica), e os visitantes com IPv6 continuam chegando aos endereços do Cloudflare.

**SSL/TLS.**
1. *SSL/TLS → Overview*: **Full (strict)**.
2. *SSL/TLS → Origin Server*: crie um certificado de origem para o domínio e para `*.<domínio>`, em PEM. Salve o certificado em `certs/origem.pem` e a chave em `certs/origem.key` (pasta `certs` dentro de `backend/implantacao`, fora do Git).
3. `sudo chown -R root:root certs && sudo chmod 700 certs && sudo chmod 600 certs/origem.key && sudo chmod 644 certs/origem.pem`. O Caddy roda como root sem a capacidade de ler arquivos de outro dono (`cap_drop`): com a pasta de outro usuário, ele não sobe e o site fica com erro 521.
4. *SSL/TLS → Edge Certificates*: ligue **Always Use HTTPS**. O servidor não expõe a porta 80.

**Authenticated Origin Pulls (certificado próprio).** Qualquer conta do Cloudflare sai pelos mesmos endereços que passam no firewall. Com um certificado de cliente só seu, o Caddy recusa o que não vier da sua zona; sem `certs/aop-ca.pem`, o Caddy não sobe.
1. No servidor, gere a autoridade e o certificado de cliente, e destrua a chave da autoridade:

```sh
cd "$(mktemp -d)"
openssl ecparam -genkey -name prime256v1 -noout -out aop-ca.key
openssl req -x509 -new -key aop-ca.key -sha256 -days 5475 -subj "/CN=NexoPublico origin pull CA" \
  -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign,cRLSign" -out aop-ca.pem
openssl ecparam -genkey -name prime256v1 -noout -out aop-cliente.key
openssl req -new -key aop-cliente.key -subj "/CN=origin pull" -out aop-cliente.csr
printf 'basicConstraints=CA:FALSE\nkeyUsage=critical,digitalSignature\nextendedKeyUsage=clientAuth\n' > ext.cnf
openssl x509 -req -in aop-cliente.csr -CA aop-ca.pem -CAkey aop-ca.key -CAcreateserial -days 5475 -sha256 \
  -extfile ext.cnf -out aop-cliente.pem
shred -u aop-ca.key
sudo install -o root -g root -m 644 aop-ca.pem /srv/nexopublico/nexopublico/backend/implantacao/certs/
```

2. Crie um token de API com *Zone → SSL and Certificates → Edit* e *Zone → Zone → Read*, restrito à zona e válido por um dia. Leia-o com `read -rs`, sem passar pelo histórico do shell.
3. Envie o certificado e a chave do cliente com `POST /zones/<zona>/origin_tls_client_auth` (campos `certificate` e `private_key`). Com o status `active`, ligue com `PUT /zones/<zona>/origin_tls_client_auth/settings` e `{"enabled": true}`. Apague `aop-cliente.key` e o token do servidor, e revogue o token.
4. Só então suba o Caddy. Na ordem inversa, o site cai com erro 525 até o Cloudflare apresentar o certificado.

**Cache da API.** *Caching → Cache Rules*, regra 1: caminho começa com `/api/` → *Eligible for cache*, TTL da borda *Use cache-control header if present*. O backend só marca como cacheáveis as respostas 200 de `GET`; as demais (erros, 202, 429) saem com `no-store`.

**Cache na borda (páginas).** Os dados só mudam nas cargas, então o Cloudflare guarda as páginas públicas e a origem recebe cada endereço uma vez por período.
1. Regra 2, abaixo da da API: o caminho **não** começa com `/api/`, `/painel`, `/conta`, `/entrar`, `/cadastro`, `/sair`, `/seguir`, `/recuperar-senha` nem `/visita`, **e** o cookie `__Host-nexo_sessao` não está presente → *Eligible for cache*; TTL da borda *Use cache-control header if present, bypass cache if not*; TTL do navegador *Respect origin*.
2. No `.env`, `NEXO_CACHE_BORDA=3600` (segundos de cada página na borda).
3. Token de API (*My Profile → API Tokens → Create Token → Custom*) só com **Zone → Cache Purge → Purge**, restrito à zona. No `.env`, `NEXO_CLOUDFLARE_TOKEN` e `NEXO_CLOUDFLARE_ZONA` (o *Zone ID*). Ao fim de cada carga que grava dados, o backend limpa o cache (`Edge cache purged` no log), e `atualizar.sh` faz o mesmo quando o frontend muda.
4. *Caching → Tiered Cache*: ligue o *Smart Tiered Cache*.
5. *Rules → Configuration Rules*: desligue o *Browser Integrity Check* para `/api/`, que bloquearia clientes da API sem navegador.

Para conferir, abra uma página duas vezes: a segunda resposta traz `cf-cache-status: HIT`.

## 4. Variáveis

```sh
cd /srv/nexopublico/nexopublico/backend/implantacao
cp .env.exemplo .env && chmod 600 .env
openssl rand -hex 32   # uma vez para cada senha
```

Preencha seguindo os comentários de `.env.exemplo`, que é a referência de cada variável. Valores com espaço ou `< >` vão entre aspas duplas. Contas de usuário ficam desligadas (`NEXO_CONTAS=false`); para ligá-las, siga [`contas-email.md`](contas-email.md). O painel `/painel` fica desligado enquanto `NEXO_PAINEL_SENHA` estiver vazio, e fechado a quem está fora de `NEXO_PAINEL_IPS`.

## 5. Subir

Antes, na máquina de desenvolvimento, rode `./mvnw verify` em `backend/` e `npm test` em `frontend/`: as imagens são construídas sem os testes (os do backend dependem do Postgres embutido), e o push para o servidor não passa pela CI.

```sh
docker compose build backend && docker compose build frontend   # um por vez, pela memória
docker compose up -d --wait
docker compose ps                 # todos "healthy"
docker compose logs -f backend    # migrações do Flyway e início da aplicação
```

Na primeira subida, o Postgres roda `postgres/01-papeis.sh`: cria `nexopublico` (dono do esquema, usado só pelo Flyway), `nexopublico_app` (a aplicação, sem DDL) e a extensão `pg_stat_statements`. O script só roda com o volume vazio. Se o volume já existia, apague-o e recarregue os dados, ou crie os papéis à mão seguindo o script.

## 6. Cargas

Não há primeira carga manual: com `NEXO_AGENDAMENTO=true`, o reparo automático (`DataRepair`, a cada 2 minutos) carrega, um item por vez, o que falta no banco: primeiro os cadastros de cada legislatura desde a que estava em curso em 2008, depois os anos de 2008 até o corrente, do mais novo ao mais antigo. Um servidor novo se reconstrói em algumas horas. Depois, no horário de Brasília, a carga diária (05:30) atualiza o ano corrente (em janeiro, também o anterior) e a semanal (domingo, 04:00) os cadastros da legislatura atual. Detalhes em [`cargas.md`](../docs/cargas.md).

Cargas manuais usam o `/admin`, alcançável só pelo próprio servidor. Da sua máquina, abra um túnel e use, na pasta `backend/implantacao` da sua cópia, `carga.sh` (ou `carga.ps1` no Windows), que lê a senha de `NEXO_ADMIN_PASSWORD`:

```sh
ssh -N -L 8080:localhost:8080 nexo@<servidor>
read -rs NEXO_ADMIN_PASSWORD && export NEXO_ADMIN_PASSWORD   # em outro terminal
./carga.sh status
./carga.sh ano 2026 --forcar
```

**Pasta dos arquivos.** Os arquivos baixados da Câmara (`bruto`) e a base para download (`exportacao`) ficam em volumes do Docker. Para usar uma pasta do servidor (outro disco, uma pasta no backup do provedor):

```sh
sudo mkdir -p /srv/nexopublico-dados/bruto /srv/nexopublico-dados/exportacao
sudo chown -R 10001 /srv/nexopublico-dados    # usuário do contêiner do backend
sed -i -e 's|^NEXO_PASTA_BRUTO=.*|NEXO_PASTA_BRUTO=/srv/nexopublico-dados/bruto|' \
  -e 's|^NEXO_PASTA_EXPORTACAO=.*|NEXO_PASTA_EXPORTACAO=/srv/nexopublico-dados/exportacao|' .env
docker compose up -d backend
```

Copiar o conteúdo dos volumes antigos é opcional: 30 segundos depois de subir (e a cada 6 horas), o backend refaz os arquivos da base que faltam no disco (`DatasetExportRepair`), e os arquivos brutos são baixados de novo a cada carga.

## 7. Backup

Tudo o que vem da Câmara pode ser recarregado (em horas); a contagem de visitas e as contas de usuário só existem no banco.

**Diário, no servidor, guardando 14 dias.** O dump é gravado em `dump.part` e só vira `.dump` quando o `pg_dump` termina sem erro: um dump interrompido não entra na rotação. A pasta fica só para o root, porque os dumps trazem os e-mails e os hashes de senha das contas. Não há cópia fora do servidor: a perda do disco leva os backups junto.
```sh
sudo install -d -m 700 /srv/nexopublico/backups
echo '15 3 * * * root cd /srv/nexopublico/nexopublico/backend/implantacao && docker compose exec -T postgres pg_dump -U nexopublico -Fc nexopublico > /srv/nexopublico/backups/dump.part && mv /srv/nexopublico/backups/dump.part /srv/nexopublico/backups/nexopublico-$(date +\%F).dump && find /srv/nexopublico/backups -name "*.dump" -mtime +14 -delete' | sudo tee /etc/cron.d/nexopublico-backup
```

Para conferir que um dump pode ser lido: `sudo sh -c 'docker compose exec -T postgres pg_restore --list < /srv/nexopublico/backups/nexopublico-<data>.dump' | head`.

**Restauração** (como `postgres`: a extensão `pg_stat_statements` pertence ao superusuário, e o dono de cada objeto vem do próprio dump):
```sh
docker compose stop backend frontend
sudo sh -c 'docker compose exec -T postgres pg_restore -U postgres -d nexopublico --clean --if-exists < /srv/nexopublico/backups/nexopublico-<data>.dump'
docker compose start backend frontend
```

## 8. Atualização

Na sua máquina, `git push servidor main`. No servidor:

```sh
cd /srv/nexopublico/nexopublico/backend/implantacao && ./atualizar.sh
```

O script baixa o repositório, reconstrói um de cada vez o que mudou (backend, depois frontend), sobe os contêineres e espera todos ficarem saudáveis, reinicia o Caddy se o `Caddyfile` ou o `cloudflare-ips.caddy` mudou e limpa o cache do Cloudflare se o frontend mudou (sem isso, as páginas guardadas apontam para os arquivos JavaScript do build anterior). `--forcar` refaz tudo sem commits novos. Se o `git pull` recusar por `cloudflare-ips.caddy` alterado pelo firewall, rode `git checkout -- cloudflare-ips.caddy`, repita e depois `sudo systemctl restart nexo-firewall-cloudflare`.

**Uma vez por mês**, as correções das imagens base, que chegam sob a mesma versão:
```sh
docker compose pull postgres caddy && docker compose build --pull backend && docker compose build --pull frontend
docker compose up -d --wait
```
As versões novas (Postgres, Caddy, Node, Temurin) chegam como pull requests do Dependabot.

## 9. Verificação

```sh
curl -sI https://nexopublico.app.br/                    # 200
curl -s  https://nexopublico.app.br/api/sobre/fonte     # situação da API e do portal da Câmara
curl -sI https://nexopublico.app.br/admin/cargas        # 404: não exposto
```

IP do visitante: 80 requisições ao mesmo tempo, cada uma com um `X-Real-IP` forjado e um parâmetro diferente (para fugir do cache). Umas 40 respostas devem ser 200 e o restante 429: o cabeçalho do cliente é ignorado, e todas caem no balde do IP real (120 por minuto, rajada de 40).

```sh
seq 80 | xargs -P 40 -I{} curl -s -o /dev/null -w '%{http_code}\n' -H "X-Real-IP: 10.0.0.{}" \
  "https://nexopublico.app.br/api/sobre/dados?n={}" | sort | uniq -c
```

## 10. Depois de implantar

Nenhum destes passos é necessário para o site funcionar.

**Cloudflare.** *Network → IPv6 Compatibility* ligada, e *Network → Pseudo IPv4* desligado ou em *Add header*: no modo *Overwrite headers*, o `CF-Connecting-IP` traz um IPv4 derivado, e o limite por bloco /64 deixa de valer.

**Buscadores.** No Google Search Console, adicione a propriedade de domínio `nexopublico.app.br`, verifique pelo TXT no DNS do Cloudflare e envie `https://nexopublico.app.br/sitemap.xml`. No Bing Webmaster Tools, importe a propriedade do Search Console.

**Conferências** (com o site no ar):

| O que | Ferramenta | Esperado |
|---|---|---|
| Prévia de compartilhamento | Facebook Sharing Debugger, LinkedIn Post Inspector, um link no WhatsApp | Título, descrição e imagem 1200×630 de um deputado, uma votação e uma proposição |
| Sitemap | Search Console, "Sitemaps" | Índice lido, sem erros |
| Dados estruturados | Google Rich Results Test em `/dados` | Seis `Dataset` reconhecidos |
| Pacote de dados | `frictionless validate https://nexopublico.app.br/api/dados/despesas/datapackage.json` | Válido |
| Feeds | https://validator.w3.org/feed/ em `/feeds/votacoes.xml` | Atom válido |
| Incorporação | Uma página HTML com o código de "Incorporar este gráfico" | Gráfico exibido; a altura se ajusta |

**Licença.** Os dados da Câmara são de domínio público: os termos gerais do portal permitem reproduzi-los, inclusive com fins comerciais, desde que citada a fonte "Câmara dos Deputados" (www2.camara.leg.br, *Termo de uso e política de privacidade*). O CC BY 4.0 da base para download, das imagens e dos gráficos cobre só o trabalho do NexoPúblico: a organização, o tratamento, o dicionário de dados e as métricas.

## 11. Observabilidade

Backend e frontend enviam traces e métricas por OTLP (OpenTelemetry) ao Grafana Cloud. Os logs ficam no Docker, em JSON (`docker compose logs backend`), com `trace_id`, `span_id` e `request_id`: o mesmo id de requisição aparece no log do Caddy, do frontend e do backend.

**O que vai.** Traces: cada página começa no frontend e segue para o backend (cabeçalho `traceparent`), com as consultas SQL feitas dentro de cada requisição. Métricas: duração e contagem das requisições por rota (o modelo, como `/api/deputados/{id}`, nunca o endereço com valores), método e status; memória e threads da JVM e o pool de conexões; e as cargas (`nexopublico.data.load*`: duração, linhas lidas e gravadas e resultado por tipo de carga, falhas do reparo automático). A fração de páginas com trace é `OTEL_TRACES_SAMPLER_ARG` (0.2: 20%).

**Para ligar.** No Grafana Cloud (grafana.com → *My Account* → o stack → bloco *OpenTelemetry* → *Configure*), o assistente cria um token e mostra a linha `OTEL_EXPORTER_OTLP_HEADERS` já pronta. No servidor, cole o valor dela (o que vem depois do primeiro `=`) quando o `read` pedir; ele não aparece na tela nem fica no histórico:

```sh
read -rsp "Headers: " OTH; echo; OTH=${OTH//\"/}
sed -i '/^OTEL_EXPORTER_OTLP_\(ENDPOINT\|HEADERS\)=/d' .env
printf 'OTEL_EXPORTER_OTLP_ENDPOINT=%s\nOTEL_EXPORTER_OTLP_HEADERS="%s"\n' "https://otlp-gateway-prod-sa-east-1.grafana.net/otlp" "$OTH" >> .env
unset OTH
docker compose up -d --wait
```

Se o assistente mostrar só o token, o cabeçalho é `Authorization=Basic%20` seguido de `base64 -w0` de `<instanceId>:<token>`; o Instance ID é o número no fim do endereço da página do stack (`.../stacks/<número>`). Para desligar, esvazie `OTEL_EXPORTER_OTLP_ENDPOINT`: sem ele, nada é enviado.

**Dashboard.** `observabilidade/dashboard-nexopublico.json`: no Grafana, *Dashboards → New → Import → Upload dashboard JSON file*. Visão geral (páginas por minuto, erros 5xx, tempo das páginas, cargas das últimas 26 h), site, API e banco (com o acerto de cada cache em memória), e cargas de dados. Atualizado o arquivo, importe de novo por cima (mesmo uid).

**Alertas.** `observabilidade/alertas-grafana.json` é a exportação das regras (pasta *NexoPúblico*, grupo `nexopublico`, avaliado a cada minuto), com aviso pelo ponto de contato de e-mail. Sem dados, cada regra fica normal: madrugada sem visitas não dispara.

| Regra | Dispara quando | Por quê |
|---|---|---|
| Site com erros | mais de 5% das páginas em 5xx por 10 min | `or vector(0)` mantém a razão em zero quando não há nenhum 5xx |
| Site lento | p95 das páginas acima de 3 s por 10 min | sem tráfego o quantil é NaN e a regra não dispara |
| Reparo automático falhando | 3 falhas ou mais em 6 h | uma falha isolada (portal da Câmara fora) é normal: o reparo tenta de novo |
| Carga diária não rodou | nenhuma carga concluída em 26 h, por 30 min | a diária roda às 05:30; 26 h dão folga para uma carga demorada. Só vale depois da primeira carga registrada (`count_over_time` de 7 dias): antes, fica sem dados, e não há alarme falso |

Para criar ou recriar as regras a partir do arquivo, crie no Grafana um token de service account com papel Editor (*Administration → Users and access → Service accounts*) e, no servidor:

```sh
read -rsp "Token: " GRAFANA_TOKEN; echo; export GRAFANA_TOKEN
python3 observabilidade/importar-alertas.py https://<stack>.grafana.net
unset GRAFANA_TOKEN
```

O script grava o grupo inteiro pela API de provisionamento e deixa as regras editáveis na interface; `--simular` mostra o que seria enviado. Apague o token depois. Mudou uma regra no Grafana: exporte de novo (*Alert rules → Export*) e substitua o arquivo.

**Monitor de disponibilidade.** Os alertas acima dependem das métricas do próprio servidor: com ele fora do ar, elas param e nada dispara. O Synthetic Monitoring do Grafana testa o site de fora, a cada minuto, de São Paulo (check *Site (origem)*, tipo API Endpoint, com alerta de falha). O Cloudflare guarda a página inicial por até 1 h e a API por até 4 h, e um teste simples seguiria verde com a origem caída; por isso o check manda o cabeçalho `Cookie: __Host-nexo_sessao=sintetico`, que a regra de cache das páginas não guarda (seção 3), e o pedido chega ao Caddy, ao frontend e ao backend. Ele também exige SSL e o texto `NexoP.blico` na resposta (*Invert match*). O cookie inválido é tratado como visitante anônimo e não conta visita (a contagem depende de JavaScript). Um check por minuto de um local usa cerca de 43 mil das 100 mil execuções mensais do plano gratuito.

**O que nunca vai** (LGPD; a política de privacidade promete o IP do visitante só em memória): IP do cliente (`X-Real-IP`, `X-Forwarded-For`, `CF-Connecting-IP`), user agent, cookies, `Authorization`, cabeçalhos `X-Nexo-*`, corpos de requisição, e-mails, tokens, query strings, valores das consultas SQL e mensagens de exceção. O backend remove esses atributos antes de exportar (`infrastructure/observability/TelemetryPrivacy`, provado em `TelemetryPrivacyTest`), e o Caddy descarta o `traceparent` vindo de fora, para que um visitante não escolha o trace.

