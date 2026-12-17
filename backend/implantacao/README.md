# Implantação

Um servidor (VPS) com Docker Compose, atrás do Cloudflare:

```
visitante → Cloudflare → Caddy (443) ─┬→ frontend (páginas) ─→ backend ─→ Postgres
                                      └→ backend (/api, /swagger-ui.html, /v3/api-docs)
```

- Só o Caddy tem porta pública, e o firewall só aceita conexões do Cloudflare nela.
- O backend e o frontend ficam numa rede interna do Docker.
- `/admin`, `/interno` e `/actuator` não passam pelo Caddy, que responde 404. As cargas manuais usam um túnel SSH (seção 6).

Arquivos desta pasta:

| Arquivo | Conteúdo |
|---|---|
| `compose.yaml` | Postgres 18, backend, frontend e Caddy |
| `Caddyfile` | Proxy reverso: IP do visitante, rotas públicas e certificado |
| `.env.exemplo` | Variáveis a preencher; a cópia `.env` não vai para o git |
| `certs/` | Certificado de origem do Cloudflare; não vai para o git |

## 1. Servidor

| Recurso | Mínimo sugerido | Base da estimativa |
|---|---|---|
| CPU | 2 vCPU | cargas e consultas de análise em paralelo com o tráfego |
| Memória | 4 GB | limites do `compose.yaml`: backend 1,5 GB e frontend 512 MB; o restante fica para o Postgres e o sistema |
| Disco | 80 GB | banco medido com 9 anos carregados: 1,54 GB, ou 2,5 GB contando o WAL; mais cerca de 2 GB de arquivos brutos da Câmara e espaço para backups |

Os números de disco vêm de uma medição local, com os anos de 2018 a 2026 carregados. Eles crescem a cada ano incluído.

No servidor:
1. Instale o Docker Engine e o plugin Compose, conforme a documentação do Docker para a distribuição.
2. Clone os dois repositórios lado a lado:

```sh
mkdir -p /srv/nexopublico && cd /srv/nexopublico
git clone <repositório do backend>  nexopublico-backend
git clone <repositório do frontend> nexopublico-frontend
```

Com outra estrutura de pastas, defina `NEXO_FRONTEND_DIR` no `.env` com o caminho relativo a esta pasta.

## 2. Firewall

| Porta | Origem permitida | Uso |
|---|---|---|
| 22 | o seu IP, ou uma faixa restrita | SSH |
| 443 | faixas do Cloudflare (https://www.cloudflare.com/ips/) | tráfego do site |
| demais | nenhuma | — |

Use o firewall do painel do provedor quando houver. O motivo: portas publicadas pelo Docker não passam pelas regras do `ufw` nem do `firewalld`, porque o Docker insere as próprias regras no iptables antes delas. Sem firewall no provedor, as regras para as portas do Docker vão na cadeia `DOCKER-USER`.

Por que a porta 443 aceita só o Cloudflare:
- O Caddy só aceita o cabeçalho `CF-Connecting-IP` quando a conexão vem de um endereço do Cloudflare. Ele faz essa verificação por conta própria.
- O firewall acrescenta outra garantia: ninguém contorna o cache e o limite do Cloudflare chamando o servidor direto.

A porta 8080 do backend fica presa ao loopback (`127.0.0.1`) e não precisa de regra.

**Sem firewall no provedor: `firewall-cloudflare.sh`.** O script baixa a lista do Cloudflare e monta a cadeia `NEXO-CF` (chamada pela `DOCKER-USER`) e as regras do `ufw` para a 443. Ele também mantém `cloudflare-ips.caddy`, o trecho do Caddyfile com as faixas em que o Caddy confia, e reinicia o Caddy quando a lista muda. Instale-o para rodar ao subir o Docker e toda semana:

```sh
sudo install -m 755 firewall-cloudflare.sh /usr/local/sbin/nexo-firewall-cloudflare
sudo tee /etc/systemd/system/nexo-firewall-cloudflare.service >/dev/null <<'EOF'
[Unit]
Description=Porta 443 apenas para o Cloudflare
After=docker.service network-online.target
Wants=network-online.target
PartOf=docker.service

[Service]
Type=oneshot
RemainAfterExit=yes
ExecStart=/usr/local/sbin/nexo-firewall-cloudflare

[Install]
WantedBy=multi-user.target docker.service
EOF
sudo tee /etc/systemd/system/nexo-firewall-cloudflare.timer >/dev/null <<'EOF'
[Unit]
Description=Atualiza semanalmente as faixas do Cloudflare

[Timer]
OnCalendar=weekly
RandomizedDelaySec=1h
Persistent=true

[Install]
WantedBy=timers.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now nexo-firewall-cloudflare.service nexo-firewall-cloudflare.timer
```

Confira com `sudo iptables -n -L NEXO-CF` (uma linha `RETURN` por faixa e, por último, `DROP`). A porta 443 é publicada só em IPv4 (`compose.yaml`), e o domínio não tem registro `AAAA`.

## 3. Cloudflare

**DNS.** Crie um registro `A` do domínio para o IPv4 do servidor, com o proxy ligado (nuvem laranja), e um `CNAME` de `www` para o domínio. Não crie `AAAA`: o Caddy só escuta em IPv4 (`compose.yaml`), e os visitantes continuam chegando por IPv6 aos endereços do próprio Cloudflare.

**SSL/TLS.**
1. Em *SSL/TLS → Overview*, escolha o modo **Full (strict)**.
2. Em *SSL/TLS → Origin Server*, crie um certificado de origem para o domínio. O formato é PEM e a validade, à sua escolha.
3. Salve no servidor:
   - o certificado em `implantacao/certs/origem.pem`;
   - a chave em `implantacao/certs/origem.key`.
4. Ajuste as permissões: `sudo chown -R root:root certs && sudo chmod 700 certs && sudo chmod 600 certs/origem.key && sudo chmod 644 certs/origem.pem`. O Caddy roda como root, mas sem a capacidade de ler arquivos de outro dono (`cap_drop` no `compose.yaml`): com a pasta de outro usuário, ele não sobe e o site fica com erro 521.
5. Em *SSL/TLS → Edge Certificates*, ligue **Always Use HTTPS**. O redirecionamento de HTTP para HTTPS acontece no Cloudflare, por isso o servidor não expõe a porta 80.

O certificado de origem só é válido para o Cloudflare. Um navegador que acessasse o servidor direto o recusaria. Isso não é problema, porque o firewall não permite esse acesso.

**Cache da API.** Por padrão, o Cloudflare não guarda respostas JSON. Para que ele respeite o `Cache-Control` que o backend envia em `/api/**`, crie uma *Cache Rule*:
- condição: caminho começa com `/api/`;
- ação: *Eligible for cache*;
- TTL da borda: *Use cache-control header if present*.

O backend envia `no-store` em erros, 202 e 429, que portanto não ficam em cache. Respostas servidas do cache não chegam ao servidor e não gastam o limite de requisições.

**Authenticated Origin Pulls (certificado próprio).** O firewall só deixa o Cloudflare chegar à porta 443, mas qualquer conta do Cloudflare sai pelos mesmos endereços. Com um certificado de cliente só seu, o Caddy recusa o que não vier da sua zona. O Caddyfile exige `certs/aop-ca.pem`: sem esse arquivo, o Caddy não sobe.
1. No servidor, gere a autoridade e o certificado de cliente, e destrua a chave da autoridade. Sem ela, ninguém emite outro certificado aceito:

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
sudo install -o root -g root -m 644 aop-ca.pem /srv/nexopublico/nexopublico-backend/implantacao/certs/
```

2. Crie um token de API só com *Zone → SSL and Certificates → Edit* e *Zone → Zone → Read*, restrito à zona e com validade de um dia. Grave-o no servidor sem passar por mensagens nem pelo histórico do shell (`read -rs`).
3. Envie o certificado e a chave do cliente com `POST /zones/<zona>/origin_tls_client_auth` (campos `certificate` e `private_key`). Espere o status `active` e ligue a opção com `PUT /zones/<zona>/origin_tls_client_auth/settings` e `{"enabled": true}`. Depois apague `aop-cliente.key` e o token do servidor, e revogue o token: o Cloudflare guarda a sua cópia da chave.
4. Só então suba o Caddy com este Caddyfile. Na ordem inversa, o site cai com erro 525 até o Cloudflare passar a apresentar o certificado.

**Cache na borda (páginas).** Os dados só mudam nas cargas, por isso o Cloudflare pode guardar as páginas públicas e servi-las sem chegar ao servidor. É o que mais aumenta a capacidade do site (relatório 24, seção 5): a origem passa a receber cada endereço uma vez por período, e não cada visita.
1. No `.env`, defina `NEXO_CACHE_BORDA` com os segundos que cada página pode ficar na borda. **3600** (1 hora) é o ponto de partida. O aviso de situação da Câmara no topo das páginas pode ficar até esse tempo atrasado. Com a limpeza do passo 3 funcionando, dá para subir até 86400 (1 dia).
2. Crie uma segunda *Cache Rule*, abaixo da da API:
   - condição: o caminho **não** começa com `/api/`, `/painel`, `/conta`, `/entrar`, `/cadastro`, `/sair`, `/seguir`, `/recuperar-senha` nem `/visita`, **e** o cookie da sessão (`__Host-nexo_sessao`) não está presente;
   - ação: *Eligible for cache*;
   - TTL da borda: *Use cache-control header if present, bypass cache if not*;
   - TTL do navegador: *Respect origin* (as páginas pedem `max-age=0`).
3. Crie um token de API (*My Profile → API Tokens → Create Token → Custom*) só com a permissão **Zone → Cache Purge → Purge**, restrito à zona do domínio. No `.env`, defina `NEXO_CLOUDFLARE_TOKEN` com o token e `NEXO_CLOUDFLARE_ZONA` com o *Zone ID* (painel da zona, coluna da direita). Ao fim de cada carga, o backend limpa o cache, e o log mostra `Edge cache purged after the data load`.
4. Em *Caching → Tiered Cache*, ligue o *Smart Tiered Cache*: os pontos de presença pedem a um nível intermediário antes de pedir ao servidor.

O frontend só marca como públicas as respostas 200 de leitura sem cookie. Erros e 503 saem com `no-store`, as páginas com sessão saem `private, no-store`, e uma proposição ainda esperando a Câmara não fica em cache. Para conferir, abra uma página duas vezes e veja o cabeçalho `cf-cache-status: HIT` na segunda.

**As visitas com o cache ligado.** Uma página servida pela borda não chega ao servidor, então a contagem muda de lugar: o navegador avisa cada página vista (`POST /visita`), com os mesmos dados de antes (IP e User-Agent da requisição, só para o hash do dia, e a origem externa). Visitas sem JavaScript deixam de ser contadas. Com `NEXO_CACHE_BORDA=0`, o servidor conta as páginas que serve, como antes.

**Limite na borda (opcional).** Uma regra de *Rate limiting* por IP em `/api/` ou no site inteiro bloqueia excessos antes que cheguem ao servidor. O número de regras e os períodos disponíveis dependem do plano e não foram conferidos para este documento. O limite do backend (120 requisições por minuto, rajada de 40, por IP) vale de qualquer forma.

**Cabeçalhos de segurança.** O Caddy envia em todas as respostas:
- HSTS (`max-age=31536000`, sem `includeSubDomains` nem `preload`);
- `nosniff`, `Referrer-Policy` e `Permissions-Policy`;
- uma CSP que libera só as origens externas usadas (fontes do Google e fotos da Câmara) e proíbe frames, plugins, `<base>` e formulários para outros sites. A exceção é `/incorporar/*` (gráficos para outros sites), que pode ser exibido em iframe por qualquer site (`frame-ancestors *`) e não aceita formulários.

A CSP mantém `'unsafe-inline'` em `script-src`, porque os scripts de hidratação do React Router mudam a cada página. Uma CSP estrita exigiria um nonce gerado pelo frontend. Se o Cloudflare também enviar HSTS, deixe só um dos dois ligado.

**Limite de páginas.** Além do limite da API, o servidor do site limita as páginas por visitante: 60 por minuto, rajada de 30, ajustáveis por `NEXO_LIMITE_PAGINAS_POR_MINUTO` e `NEXO_LIMITE_PAGINAS_RAJADA`.

**Faixas de IP.** As faixas em `Caddyfile` e no firewall foram copiadas de https://www.cloudflare.com/ips/. O Cloudflare as altera raramente. Confira antes de implantar e, depois, periodicamente.

## 4. Variáveis

```sh
cd /srv/nexopublico/nexopublico-backend/implantacao
cp .env.exemplo .env
openssl rand -hex 32   # uma vez para cada senha
```

| Variável | Uso |
|---|---|
| `NEXO_DOMINIO` | domínio público, sem `https://` (ex.: `nexopublico.app.br`). Vira também `NEXO_SITE_URL` do frontend: endereço canônico, prévias, sitemap, feeds e citações. Fica gravado na imagem do frontend (origem aceita nos formulários atrás do Caddy): ao mudar o domínio, `docker compose build frontend` |
| `NEXO_DB_ADMIN_PASSWORD` | superusuário `postgres`: só para manutenção, nunca usado pela aplicação |
| `NEXO_DB_PASSWORD` | `nexopublico`, dono do banco e dos esquemas: usado só pelas migrações (Flyway) e pelo backup |
| `NEXO_DB_APP_PASSWORD` | `nexopublico_app`, a conexão da aplicação: lê e grava dados, sem criar nem alterar tabelas |
| `NEXO_ADMIN_PASSWORD` | senha de `/admin` (usuário `admin`) |
| `NEXO_INTERNO_SENHA` | credencial entre o frontend e o backend: registro de visitas e limite por visitante |
| `NEXO_PAINEL_SENHA` | senha do painel `/painel` (opcional; vazio desliga o painel). Mínimo de 20 caracteres: com menos, o frontend não sobe. Após 5 senhas erradas em 15 min, o IP espera o fim da janela |
| `NEXO_PAINEL_IPS` | IPs ou faixas que podem abrir `/painel`, separados por espaço (opcional). Para os outros, o Caddy responde 404. Vazio: ninguém de fora, mesmo com `NEXO_PAINEL_SENHA`; `0.0.0.0/0 ::/0` abre a todos |
| `NEXO_TURNSTILE_CHAVE`, `NEXO_TURNSTILE_SEGREDO` | Cloudflare Turnstile no cadastro e na recuperação de senha (opcional; liga só com as duas). Impede que robôs esgotem o teto diário de e-mails |
| `NEXO_CACHE_BORDA` | segundos que o Cloudflare pode guardar cada página pública (seção 3, "Cache na borda"). `0` (padrão) desliga; recomendado: `3600` |
| `NEXO_CLOUDFLARE_ZONA`, `NEXO_CLOUDFLARE_TOKEN` | limpeza do cache do Cloudflare ao fim de cada carga (opcional; liga só com os dois). O token deve ter só a permissão *Cache Purge* da zona |
| `NEXO_FRONTEND_REPLICAS` | processos do frontend, um por núcleo (padrão 2). O Caddy manda cada visitante sempre ao mesmo processo |
| `NEXO_AGENDAMENTO` | cargas automáticas; `true` por padrão |
| `NEXO_REPOSITORIO_URL` | link do repositório no rodapé (opcional) |
| `NEXO_PASTA_BRUTO`, `NEXO_PASTA_EXPORTACAO` | pastas do servidor para os arquivos da Câmara e a base para download (opcional; seção 6, "Pasta dos arquivos"). Sem elas, volumes do Docker |

O `compose.yaml` também define, sem precisar do `.env`, `NEXO_CABECALHO_IP=X-Real-IP` no backend e no frontend. É o cabeçalho que o Caddy sobrescreve com o IP do visitante.

## 5. Subir

Antes, na máquina de desenvolvimento, rode `./mvnw test`. A imagem é construída sem os testes, porque eles dependem do Postgres embutido.

No servidor:

```sh
docker compose up -d --build
docker compose ps                 # backend e postgres devem aparecer como "healthy"
docker compose logs -f backend    # migrações do Flyway e início da aplicação
```

Na primeira subida:
1. O Postgres roda `postgres/01-papeis.sh`, que cria os papéis `nexopublico` e `nexopublico_app` e a extensão `pg_stat_statements` (custo de cada consulta: `SELECT calls, total_exec_time, shared_blk_read_time, query FROM pg_stat_statements ORDER BY total_exec_time DESC LIMIT 20`, como `postgres`). Esse script só roda com o volume vazio. A memória do Postgres (`shared_buffers`, `work_mem` e afins) fica no `command` do `compose.yaml`, ajustada para 2 vCPU e 4 GB (Hostear Enterprise KVM H4).
2. O Flyway cria o esquema no banco, conectado como `nexopublico`.

Os dois papéis usados pelo backend não são superusuários. O da aplicação não consegue criar, alterar ou apagar tabelas, nem executar programas pelo banco (`COPY ... PROGRAM`).

Se o volume do banco já existia antes de `01-papeis.sh` (o banco foi criado com `nexopublico` como superusuário), os papéis não são criados sozinhos. Nesse caso, apague o volume e recarregue os dados, ou crie os papéis à mão seguindo o script.

## 6. Cargas

As cargas manuais usam o `/admin`, alcançável só pelo próprio servidor. Da sua máquina, abra um túnel:

```sh
ssh -N -L 8080:localhost:8080 usuario@servidor
```

Em outro terminal, sem a senha na linha de comando (o curl pede a senha):

```sh
curl -u admin -X POST 'http://localhost:8080/admin/cargas/cadastros?legislatura=57' -m 900
curl -u admin -X POST  http://localhost:8080/admin/cargas/anos/2026 -m 900
curl -u admin          http://localhost:8080/admin/cargas            # situação das cargas recentes
curl -u admin -X POST  http://localhost:8080/admin/cargas/exportacoes/2025 -m 900   # base para download do ano
```

As cargas regeneram sozinhas os arquivos da base para download (`/dados`) do ano que mudou. A chamada de `exportacoes` só é necessária para gerar anos carregados antes desta funcionalidade. Os arquivos ficam no volume `exportacao` (cerca de 11 MB por ano, medidos com 2025).

**Primeira carga.**
1. Cadastros das legislaturas desejadas: 57, 56, 55.
2. Os anos, um por vez, do mais recente para o mais antigo.

Cada ano leva minutos, e o `-m 900` dá até 15 minutos à requisição.

**Cargas automáticas** (com `NEXO_AGENDAMENTO=true`, horário de Brasília):
- todo dia às 05:30, o ano corrente;
- todo domingo às 04:00, os cadastros da legislatura atual.

**Reparo automático** (também com `NEXO_AGENDAMENTO=true`). Um minuto depois de subir e a cada 2 minutos (`nexopublico.reparo.intervalo`), o backend confere no registro de cargas quais legislaturas e anos, de 2008 até o ano corrente, ainda não estão no banco, e carrega um por vez: primeiro os cadastros, depois os anos, do mais recente para o mais antigo. Em janeiro, o ano novo fica com a carga diária. Um servidor novo ou um banco perdido se reconstrói sozinho em algumas horas, sem a primeira carga manual. Um item que falha só é tentado de novo depois de 1 hora. Enquanto faltar algum ano, o site mostra no topo das páginas o aviso "Dados em atualização", com os anos que faltam (`anosFaltando` em `/api/sobre/fonte`). Com tudo carregado, cada rodada é uma leitura do registro de cargas.

Uma carga que encontra o arquivo da Câmara fora do formato ou dos limites de sanidade fica como **RECUSADA**. Nesse caso, o banco mantém a última carga válida.

**Pasta dos arquivos.** Os arquivos baixados da Câmara (`bruto`, cerca de 430 MB por ano, medidos com 2025) e a base
para download (`exportacao`) ficam, por padrão, em volumes do Docker. Para guardá-los numa pasta escolhida do
servidor (um disco à parte, uma pasta incluída no backup do provedor), crie as pastas, entregue-as ao usuário do
contêiner (uid 10001) e informe-as no `.env`:

```sh
sudo mkdir -p /srv/nexopublico-dados/bruto /srv/nexopublico-dados/exportacao
sudo chown -R 10001 /srv/nexopublico-dados
printf 'NEXO_PASTA_BRUTO=/srv/nexopublico-dados/bruto\nNEXO_PASTA_EXPORTACAO=/srv/nexopublico-dados/exportacao\n' >> .env
docker compose up -d backend
```

Os arquivos já baixados ficam no volume antigo: copie-os para a pasta antes de trocar, para não baixar tudo de
novo. Em sistemas com SELinux (Fedora, RHEL), acrescente `:z` ao fim das duas linhas de volume do backend no
`compose.yaml`.

Fora do Docker (backend rodando pelo Maven), o padrão é `~/nexopublico-dados/bruto` e `~/nexopublico-dados/exportacao`;
`NEXO_DIRETORIO_BRUTO` e `NEXO_DIRETORIO_EXPORTACAO` trocam essas pastas.

## 7. Backup

**O que se perde sem backup.**
- Tudo o que vem da Câmara pode ser recarregado, mas uma recarga completa leva horas.
- A contagem de visitas não pode ser reconstruída: ela só existe no banco.

**Backup diário** (exemplo com `cron` no servidor, guardando 14 dias):

```sh
# /etc/cron.d/nexopublico-backup
15 3 * * * root cd /srv/nexopublico/nexopublico-backend/implantacao && docker compose exec -T postgres pg_dump -U nexopublico -Fc nexopublico > /srv/nexopublico/backups/nexopublico-$(date +\%F).dump && find /srv/nexopublico/backups -name '*.dump' -mtime +14 -delete
```

Crie a pasta antes: `mkdir -p /srv/nexopublico/backups`.

Uma cópia que fica só no mesmo servidor não protege contra a perda do servidor. A cópia de fora vai cifrada para o Cloudflare R2 (decisão D-3 de `docs/spec-contas-ia-infra.md`).

**Cópia cifrada no Cloudflare R2.**
1. No painel do Cloudflare, em *R2 Object Storage*, crie o bucket `nexopublico-backups`, com localização automática.
2. Em *R2 → Manage API tokens*, crie um token com permissão *Object Read & Write* restrita a esse bucket. Anote o *Access Key ID*, o *Secret Access Key* e o *Account ID*. O segredo aparece uma vez só.
3. No servidor, instale o `rclone`, versão 1.59 ou mais nova (versões antigas recebem 401 do R2). Confira com `rclone version`.
4. Crie o remoto do R2 e, sobre ele, o remoto cifrado. O `rclone` pede os valores no terminal, e eles não ficam no histórico do shell:

```sh
rclone config create r2 s3 provider=Cloudflare env_auth=false acl=private no_check_bucket=true \
  endpoint=https://<ACCOUNT_ID>.r2.cloudflarestorage.com --all
rclone config create r2cifrado crypt remote=r2:nexopublico-backups/pg --all
```

   - No primeiro comando, informe o *Access Key ID* e o *Secret Access Key* quando forem pedidos. `no_check_bucket` é necessário com token restrito ao bucket.
   - No segundo, escolha cifrar os nomes dos arquivos e deixe o `rclone` gerar as duas senhas (`password` e `password2`).
   - **Guarde as duas senhas do `crypt` fora do servidor**, num gerenciador de senhas. Sem elas o backup não pode ser lido, e quem perder o servidor perde também o `~/.config/rclone/rclone.conf`.
5. Acrescente ao cron a cópia e a limpeza do R2, depois do `pg_dump`:

```sh
# /etc/cron.d/nexopublico-backup-r2
45 3 * * * root rclone copy /srv/nexopublico/backups r2cifrado: --include '*.dump' && rclone delete r2cifrado: --min-age 14d
```

6. Teste a restauração uma vez, numa pasta temporária: `rclone copy r2cifrado:nexopublico-<data>.dump /tmp/teste/` e `pg_restore --list /tmp/teste/nexopublico-<data>.dump`.

A franquia gratuita do R2 é de 10 GB, e 14 cópias do banco cabem nela com folga. Confira o tamanho com `rclone size r2cifrado:`.

**Restauração:**

```sh
docker compose stop backend frontend
docker compose exec -T postgres pg_restore -U nexopublico -d nexopublico --clean --if-exists < arquivo.dump
docker compose start backend frontend
```

## 8. Atualização

```sh
cd /srv/nexopublico/nexopublico-backend  && git pull
cd /srv/nexopublico/nexopublico-frontend && git pull
cd /srv/nexopublico/nexopublico-backend/implantacao && docker compose up -d --build
```

O Compose só recria os serviços cuja imagem ou configuração mudou. Se o Caddyfile mudou, rode também `docker compose restart caddy`: o arquivo é montado direto, e o Caddy segue com o conteúdo antigo até reiniciar.

**Com o cache na borda ligado, limpe-o depois de atualizar o frontend.** As páginas guardadas no Cloudflare apontam para os arquivos JavaScript da versão anterior, que deixam de existir no build novo. Sem a limpeza, elas ficam sem interatividade por até `NEXO_CACHE_BORDA` segundos. Use o mesmo token do backend, lido do `.env`:

```sh
set -a; . ./.env; set +a
curl -s -X POST "https://api.cloudflare.com/client/v4/zones/$NEXO_CLOUDFLARE_ZONA/purge_cache" \
  -H "Authorization: Bearer $NEXO_CLOUDFLARE_TOKEN" -H "Content-Type: application/json" --data '{"purge_everything":true}'
```

**Estado em memória que se perde quando o backend reinicia:**

| Estado | Efeito do reinício |
|---|---|
| Cache das análises | é recalculado na primeira consulta |
| Baldes do limite de requisições | voltam cheios |
| Sal diário das visitas | um sal novo é sorteado. Um navegador que já tinha visitado o site no dia é contado de novo, o que superestima as visitas do dia de um reinício |

## 9. Verificação

```sh
curl -sI https://<domínio>/                    # 200
curl -s  https://<domínio>/api/sobre/fonte     # situação da API e do portal da Câmara
curl -sI https://<domínio>/admin/cargas        # 404: não exposto
curl -s  https://<domínio>/robots.txt
```

Para conferir se o IP do visitante chega certo, envie 80 requisições ao mesmo tempo, cada uma com um `X-Real-IP` forjado diferente. Um parâmetro diferente em cada uma evita que o cache do Cloudflare responda no lugar do servidor. Em sequência não serve: o limite repõe 2 requisições por segundo e acompanha o ritmo.

```sh
seq 80 | xargs -P 40 -I{} curl -s -o /dev/null -w '%{http_code}
' -H "X-Real-IP: 10.0.0.{}" "https://<domínio>/api/sobre/dados?n={}" | sort | uniq -c
```

Umas 40 respostas devem ser 200 e o restante 429. Isso mostra que o cabeçalho enviado pelo cliente é ignorado e que todas as requisições caíram no mesmo balde, o do IP real. Uma regra de limite no Cloudflare pode responder 429 antes disso.

## 10. Circulação: depois de implantar

Passos fora do código para as funcionalidades de circulação (`docs/spec-circulacao.md`). Nenhum deles é necessário para o site funcionar.

**Cloudflare.**
1. *Network → IPv6 Compatibility*: ligada. Visitantes com IPv6 chegam pelo próprio endereço, e cada um tem o próprio limite por bloco /64.
2. *Network → Pseudo IPv4*: desligado ou em *Add header*. No modo *Overwrite headers*, o `CF-Connecting-IP` passa a trazer um IPv4 derivado no lugar do IPv6, e o limite deixa de agrupar o bloco /64.
3. Cache: a regra de `/api/` (seção 3) já cobre os arquivos `/api/dados/*.csv.gz`, que têm `ETag` e `Cache-Control` público. Para imagens de prévia, sitemaps e feeds, que o site serve com `Cache-Control` público, crie uma segunda *Cache Rule* para os caminhos `/imagens/`, `/sitemap`, `/sitemaps/` e `/feeds/`, com *Eligible for cache* e o TTL do cabeçalho.

**Buscadores.**
1. Google Search Console: adicione a propriedade de domínio `nexopublico.app.br`, verifique com o registro TXT no DNS do Cloudflare e envie `https://nexopublico.app.br/sitemap.xml`.
2. Bing Webmaster Tools: o mesmo, ou importe a propriedade do Search Console.
3. As impressões e os cliques ficam nesses painéis. O site mede só o que chega a ele (seção "De onde vêm as visitas" em `/sobre`).

**Conferências** (ferramentas externas, com o site no ar):

| O que | Ferramenta | Esperado |
|---|---|---|
| Prévia de compartilhamento | Facebook Sharing Debugger, LinkedIn Post Inspector, colar um link no WhatsApp | Título, descrição e imagem 1200×630 de um deputado, uma votação e uma proposição |
| Sitemap | Search Console, "Sitemaps" | Índice lido, sem erros; total de URLs igual ao de `/interno/indice` |
| Dados estruturados | Google Rich Results Test em `/dados` | Seis `Dataset` reconhecidos |
| Pacote de dados | `frictionless validate https://<domínio>/api/dados/despesas/datapackage.json` | Válido |
| Feeds | https://validator.w3.org/feed/ em `/feeds/votacoes.xml` | Atom válido |
| Incorporação | Uma página HTML qualquer com o código de "Incorporar este gráfico" | Gráfico exibido; a altura se ajusta |

**Licença.** A base para download e as imagens declaram CC BY 4.0, com a Câmara dos Deputados como fonte. Antes de divulgar a base, confira os termos de uso dos Dados Abertos da Câmara (decisão D-2 da especificação).


## 11. Contas e e-mail

Passos para ligar as contas de usuário (`NEXO_CONTAS=true`). Sem eles, o site funciona normalmente, sem contas. Ligue as contas só depois da revisão jurídica dos Termos de uso e da Política de privacidade (`docs/pendencias.md`).

**Envio pelo Brevo** (decisão D-2 de `docs/spec-contas-ia-infra.md`).
1. Crie a conta gratuita em brevo.com. O plano gratuito tem um teto diário de envios; `NEXO_EMAIL_TETO_DIARIO` (padrão 250) fica abaixo dele.
2. Em *Senders, Domains & Dedicated IPs → Domains*, adicione o domínio de envio `nexopublico.app.br` e escolha a autenticação manual. A automática pode substituir um DMARC existente.
3. O Brevo mostra os registros a criar no Cloudflare (*DNS → Records*), com valores próprios de cada conta:

| Tipo | Nome | Valor | Proxy |
|---|---|---|---|
| TXT | `@` | `brevo-code:…` (prova de que o domínio é seu) | — |
| CNAME | `brevo1._domainkey` | `b1.….dkim.brevo.com` | desligado (nuvem cinza) |
| CNAME | `brevo2._domainkey` | `b2.….dkim.brevo.com` | desligado (nuvem cinza) |
| TXT | `_dmarc` (editar o existente) | `v=DMARC1; p=none; rua=mailto:privacidade@nexopublico.app.br` | — |

   - Se o Brevo mostrar o DKIM como um único TXT, use o TXT no lugar dos dois CNAME.
   - O Brevo não exige SPF para autenticar o domínio. Se o painel pedir um, inclua `include:spf.brevo.com` no SPF que já existir no nome, sem criar um segundo registro SPF.
   - Enquanto o domínio não envia e-mail, o DMARC fica em `p=reject`. Ao ligar o Brevo, troque pelo valor da tabela; depois de algumas semanas sem falhas nos relatórios, passe a `p=quarantine`.
4. Clique em *Authenticate this domain* no Brevo. A propagação pode levar até 48 horas.
5. Em *SMTP & API → SMTP*, gere uma chave SMTP. O servidor é `smtp-relay.brevo.com`, porta 587, com STARTTLS; o usuário é o login SMTP mostrado na mesma página.
6. Grave as credenciais **só** no `.env` do servidor, editando o arquivo no próprio servidor:

```sh
NEXO_SMTP_HOST=smtp-relay.brevo.com
NEXO_SMTP_PORTA=587
NEXO_SMTP_USUARIO=<login SMTP>
NEXO_SMTP_SENHA=<chave SMTP>
NEXO_SEGREDO_CODIGOS=<openssl rand -hex 32>
```

   `chmod 600 .env`. As credenciais não vão para o git, para mensagens nem para tickets.

**Recebimento pelo Cloudflare Email Routing.** O site cita `privacidade@nexopublico.app.br` como canal dos titulares (LGPD).
1. Na zona `nexopublico.app.br`, apague antes o MX nulo (`0 .`) e o TXT `v=spf1 -all`, se existirem: com eles o Cloudflare recusa ativar o Email Routing. Depois, em *Email → Email Routing*, ative o serviço e aceite os registros MX e TXT que o Cloudflare propõe.
2. Em *Destination addresses*, cadastre a caixa pessoal do responsável e confirme pelo link recebido.
3. Em *Routing rules*, crie `privacidade@nexopublico.app.br` (e, se quiser, `contato@`) encaminhando para essa caixa.
4. Teste enviando uma mensagem de outra conta.

**Ligar e conferir.**
1. No `.env`, `NEXO_CONTAS=true`, e `docker compose up -d`.
2. Crie uma conta de teste com um endereço seu e confira que o código chega na caixa de entrada, e não no spam.
3. No e-mail recebido, *Mostrar original* (Gmail) deve indicar `DKIM: PASS` e `DMARC: PASS`.
4. Exclua a conta de teste em *Minha conta*.
