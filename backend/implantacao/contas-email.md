# Contas de usuário e e-mail

Passos para ligar as contas (`NEXO_CONTAS=true`). Por padrão elas ficam desligadas, e o site funciona sem elas. Ligue-as só depois da revisão jurídica dos Termos de uso e da Política de privacidade ([`conformidade-legal.md`](../docs/conformidade-legal.md), seção 6).

## Envio pelo Brevo

1. Crie a conta no Brevo. `NEXO_EMAIL_TETO_DIARIO` (padrão 250) deve ficar abaixo do limite diário de envios da conta.
2. Em *Senders, Domains & Dedicated IPs → Domains*, adicione `nexopublico.app.br` com autenticação manual.
3. Crie no Cloudflare (*DNS → Records*) os registros que o Brevo mostrar, com os valores da sua conta:

| Tipo | Nome | Valor | Proxy |
|---|---|---|---|
| TXT | `@` | `brevo-code:…` | — |
| CNAME | `brevo1._domainkey` | `b1.….dkim.brevo.com` | desligado (nuvem cinza) |
| CNAME | `brevo2._domainkey` | `b2.….dkim.brevo.com` | desligado (nuvem cinza) |
| TXT | `_dmarc` | `v=DMARC1; p=none; rua=mailto:privacidade@nexopublico.app.br` | — |

   - Se o Brevo mostrar o DKIM como um único TXT, use o TXT no lugar dos dois CNAME.
   - Se o painel pedir SPF, inclua `include:spf.brevo.com` no SPF do domínio, sem criar um segundo registro SPF.
   - Depois de algumas semanas sem falhas nos relatórios DMARC, passe a `p=quarantine`.
4. Clique em *Authenticate this domain*. A propagação pode levar até 48 horas.
5. Em *SMTP & API → SMTP*, gere uma chave SMTP (servidor `smtp-relay.brevo.com`, porta 587, STARTTLS; o usuário é o login SMTP da mesma página).
6. Grave as credenciais **só** no `.env` do servidor, editando o arquivo no próprio servidor:

| Variável | Valor |
|---|---|
| `NEXO_SMTP_HOST` | `smtp-relay.brevo.com` |
| `NEXO_SMTP_PORTA` | `587` |
| `NEXO_SMTP_USUARIO` | o login SMTP do passo 5 |
| `NEXO_SMTP_SENHA` | a chave SMTP do passo 5 |
| `NEXO_SEGREDO_CODIGOS` | a saída de `openssl rand -hex 32` (32 caracteres ou mais) |

## Recebimento pelo Cloudflare Email Routing

O site cita `privacidade@nexopublico.app.br` como canal dos titulares (LGPD).

1. Na zona, apague o MX nulo (`0 .`) e o TXT `v=spf1 -all`, se existirem: com eles, o Cloudflare recusa ativar o Email Routing. Em *Email → Email Routing*, ative e aceite os registros MX e TXT propostos.
2. Em *Destination addresses*, cadastre a caixa do responsável e confirme pelo link recebido.
3. Em *Routing rules*, encaminhe `privacidade@nexopublico.app.br` para essa caixa.
4. Teste com uma mensagem de outra conta.

## Ligar e conferir

1. No `.env`, `NEXO_CONTAS=true`; opcionalmente `NEXO_TURNSTILE_CHAVE` e `NEXO_TURNSTILE_SEGREDO` (*Cloudflare → Turnstile → Add widget*), contra robôs que esgotariam o teto de e-mails. Depois, `docker compose up -d --wait`.
2. Crie uma conta de teste com um endereço seu: o código deve chegar na caixa de entrada, não no spam.
3. No e-mail, *Mostrar original* (Gmail) deve indicar `DKIM: PASS` e `DMARC: PASS`.
4. Exclua a conta de teste em *Minha conta → Dados e privacidade → Excluir conta*.
