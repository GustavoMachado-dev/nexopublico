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

## 3. Cloudflare

**DNS.** Crie um registro `A` (e `AAAA`, se o servidor tiver IPv6) do domínio para o IP do servidor, com o proxy ligado (nuvem laranja).

**SSL/TLS.**
1. Em *SSL/TLS → Overview*, escolha o modo **Full (strict)**.
2. Em *SSL/TLS → Origin Server*, crie um certificado de origem para o domínio. O formato é PEM e a validade, à sua escolha.
3. Salve no servidor:
   - o certificado em `implantacao/certs/origem.pem`;
   - a chave em `implantacao/certs/origem.key`.
4. Ajuste as permissões: `chmod 600 certs/origem.key`.
5. Em *SSL/TLS → Edge Certificates*, ligue **Always Use HTTPS**. O redirecionamento de HTTP para HTTPS acontece no Cloudflare, por isso o servidor não expõe a porta 80.

O certificado de origem só é válido para o Cloudflare. Um navegador que acessasse o servidor direto o recusaria. Isso não é problema, porque o firewall não permite esse acesso.

**Cache da API.** Por padrão, o Cloudflare não guarda respostas JSON. Para que ele respeite o `Cache-Control` que o backend envia em `/api/**`, crie uma *Cache Rule*:
- condição: caminho começa com `/api/`;
- ação: *Eligible for cache*;
- TTL da borda: *Use cache-control header if present*.

O backend envia `no-store` em erros, 202 e 429, que portanto não ficam em cache. Respostas servidas do cache não chegam ao servidor e não gastam o limite de requisições.

**Limite na borda (opcional).** Uma regra de *Rate limiting* por IP em `/api/` ou no site inteiro bloqueia excessos antes que cheguem ao servidor. O número de regras e os períodos disponíveis dependem do plano e não foram conferidos para este documento. O limite do backend (120 requisições por minuto, rajada de 40, por IP) vale de qualquer forma.

**Cabeçalhos de segurança.** O Caddy envia em todas as respostas:
- HSTS (`max-age=31536000`, sem `includeSubDomains` nem `preload`);
- `nosniff`, `Referrer-Policy` e `Permissions-Policy`;
- uma CSP que libera só as origens externas usadas (fontes do Google e fotos da Câmara) e proíbe frames, plugins, `<base>` e formulários para outros sites.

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
| `NEXO_DOMINIO` | domínio público, sem `https://` (ex.: `nexopub.gfmachado.dev.br`). Vira também `NEXO_SITE_URL` do frontend: endereço canônico, prévias, sitemap, feeds e citações |
| `NEXO_DB_ADMIN_PASSWORD` | superusuário `postgres`: só para manutenção, nunca usado pela aplicação |
| `NEXO_DB_PASSWORD` | `nexopublico`, dono do banco e dos esquemas: usado só pelas migrações (Flyway) e pelo backup |
| `NEXO_DB_APP_PASSWORD` | `nexopublico_app`, a conexão da aplicação: lê e grava dados, sem criar nem alterar tabelas |
| `NEXO_ADMIN_PASSWORD` | senha de `/admin` (usuário `admin`) |
| `NEXO_INTERNO_SENHA` | credencial entre o frontend e o backend: registro de visitas e limite por visitante |
| `NEXO_AGENDAMENTO` | cargas automáticas; `true` por padrão |
| `NEXO_REPOSITORIO_URL` | link do repositório no rodapé (opcional) |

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
1. O Postgres roda `postgres/01-papeis.sh`, que cria os papéis `nexopublico` e `nexopublico_app`. Esse script só roda com o volume vazio.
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
```

**Primeira carga.**
1. Cadastros das legislaturas desejadas: 57, 56, 55.
2. Os anos, um por vez, do mais recente para o mais antigo.

Cada ano leva minutos, e o `-m 900` dá até 15 minutos à requisição.

**Cargas automáticas** (com `NEXO_AGENDAMENTO=true`, horário de Brasília):
- todo dia às 05:30, o ano corrente;
- todo domingo às 04:00, os cadastros da legislatura atual.

Uma carga que encontra o arquivo da Câmara fora do formato ou dos limites de sanidade fica como **RECUSADA**. Nesse caso, o banco mantém a última carga válida.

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

Uma cópia que fica só no mesmo servidor não protege contra a perda do servidor. Copie os arquivos para outro lugar, por exemplo com `rclone` para um armazenamento de objetos.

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

O Compose só recria os serviços cuja imagem ou configuração mudou.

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

Para conferir se o IP do visitante chega certo, envie mais de 40 requisições seguidas, cada uma com um `X-Real-IP` forjado diferente. Um parâmetro diferente em cada uma evita que o cache do Cloudflare responda no lugar do servidor:

```sh
for i in $(seq 45); do curl -s -o /dev/null -w '%{http_code} ' -H "X-Real-IP: 10.0.0.$i" "https://<domínio>/api/sobre/dados?n=$i"; done
```

A partir da 41ª, a resposta deve ser 429. Isso mostra que o cabeçalho enviado pelo cliente é ignorado e que todas as requisições caíram no mesmo balde, o do IP real. Uma regra de limite no Cloudflare pode responder 429 antes disso.
