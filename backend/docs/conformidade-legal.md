# Conformidade legal — Termos de uso e Política de privacidade

Base jurídica dos documentos publicados em `/termos` e `/privacidade` (frontend: `app/routes/termos.tsx`,
`app/routes/privacidade.tsx`, componente `app/components/documento-legal.tsx`), as decisões tomadas, as fontes
conferidas e a correspondência entre o que os documentos afirmam e o que o sistema faz.

> Este documento registra a fundamentação usada na redação. Ele não substitui parecer jurídico: a revisão por
> advogado está entre as pendências (`docs/pendencias.md`).

## 1. Versão vigente

| Item | Valor | Onde |
|---|---|---|
| Versão dos dois documentos | `2026-10-22` (anterior: `2026-10-21`) | `core/rule/PoliticaPrivacidade.VERSAO` (backend) e `app/lib/termos.ts` (frontend) |
| Registro do aceite | versão aceita e data e hora, por conta | `conta.usuario.aceite_versao` e `aceite_em` (V11) |

**Como alterar um documento:**
1. Editar o texto em `termos.tsx` ou `privacidade.tsx`.
2. Mudar a versão nos **dois** lugares acima, para a data de publicação.
3. Publicar. Toda conta com versão diferente é levada a `/conta/perfil` e só segue depois do novo aceite
   (`AtualizarPerfilUsecase`). Isso atende ao art. 8º, § 6º, da LGPD: alteração de finalidade, forma, duração,
   controlador ou compartilhamento deve ser informada com destaque, e o titular pode revogar o consentimento.
4. Se mudar o que é tratado (dado, prazo, operador), atualizar também a seção 4 deste documento.

**Histórico de versões:**

| Versão | Mudança |
|---|---|
| 2026-10-21 | Primeira versão: conta, perfil, estatísticas do público |
| 2026-10-22 | Alertas por e-mail (C2), chaves de API (C3), relatórios com IA (C4) e métricas de uso: novos dados na Política (cláusulas 3, 5, 10 e 11), cláusula 8 nova (relatórios com IA), cláusulas 8 e 9 novas nos Termos (chave de API, relatórios com IA), alertas em Comunicações e limitação de responsabilidade. As contas existentes aceitam de novo |

## 2. Legislação aplicável e verificação

Os dispositivos foram conferidos em 21/10/2026 no texto compilado do Planalto e, para as resoluções da ANPD, em
fontes secundárias (escritórios de advocacia), porque o texto integral não foi obtido do Diário Oficial.

| Norma | Dispositivos usados | Fonte conferida |
|---|---|---|
| Lei nº 13.709/2018 (LGPD) | arts. 5º, 7º (I, II, V, VI, IX; §§ 3º e 7º), 8º (§§ 2º, 5º e 6º), 9º (§ 3º), 14, 16, 18 (incisos I a IX; §§ 1º e 5º), 19, 20, 33 (II, "b"), 41, 46, 48 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm) |
| Lei nº 12.965/2014 (Marco Civil da Internet) | arts. 7º (IX e X), 15 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2011-2014/2014/lei/l12965.htm) |
| Decreto nº 8.771/2016 (regulamento do Marco Civil) | art. 13 (incisos e § 2º) | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2016/decreto/d8771.htm) |
| Lei nº 15.211/2025 (Estatuto Digital da Criança e do Adolescente) | arts. 1º, 3º, 5º, 13, 14, 26, 39 | [planalto.gov.br](https://www.planalto.gov.br/ccivil_03/_ato2023-2026/2025/lei/l15211.htm); vigência em 17/03/2026 ([Olhar Digital](https://olhardigital.com.br/2026/03/17/internet-e-redes-sociais/eca-digital-entra-em-vigor-nesta-terca-saiba-o-que-muda-na-internet-brasileira/)) |
| Lei nº 12.527/2011 (Lei de Acesso à Informação) | fundamento da publicação dos dados pela Câmara | citada, não transcrita |
| Lei nº 8.078/1990 (Código de Defesa do Consumidor) | aplicação "no que couber"; foro do domicílio do usuário | citada, não transcrita |
| Resolução CD/ANPD nº 2/2022 (agentes de pequeno porte) | dispensa de encarregado com canal de comunicação; registro simplificado; prazos em dobro | [Demarest](https://www.demarest.com.br/conselho-diretor-aprova-regulamento-de-aplicacao-da-lgpd-para-agentes-de-tratamento-de-pequeno-porte/) |
| Resolução CD/ANPD nº 15/2024 (incidentes de segurança) | comunicação em 3 dias úteis (em dobro para pequeno porte) | [Mattos Filho](https://www.mattosfilho.com.br/unico/regulamento-incidente-seguranca/) |
| Resolução CD/ANPD nº 19/2024 (transferência internacional) | cláusulas-padrão contratuais; adaptação até 23/08/2025 | [Lefosse](https://lefosse.com/noticias/transferencia-internacional-de-dados-prazo-para-adocao-das-clausulas-padrao-da-anpd-se-encerra-em-23-de-agosto/) |

## 3. Decisões

| Decisão | Escolha | Fundamento |
|---|---|---|
| Idade mínima para conta | 18 anos (`PoliticaPerfil.IDADE_MINIMA`) | Com 16 anos, o serviço seria "de acesso provável" por adolescentes (Lei 15.211/2025, art. 1º) e teria de oferecer supervisão parental e verificação de idade além da autodeclaração. O site público segue aberto a todos, sem cadastro. |
| Encarregado (DPO) | Dispensado; canal `privacidade@gfmachado.dev.br` (`NEXO_EMAIL_PRIVACIDADE`) | Res. CD/ANPD 2/2022, para agentes de pequeno porte (inclui pessoa natural que atua como controlador); LGPD, art. 41, § 3º |
| Base legal do perfil (nome, nascimento, UF, perfil de uso) | Consentimento (art. 7º, I), com informação em destaque de que é condição para a conta (art. 9º, § 3º; Marco Civil, art. 7º, IX) | Finalidade: estatísticas agregadas do público. A revogação do consentimento é feita pela exclusão da conta. |
| Prova do consentimento | Versão e momento do aceite gravados por conta | LGPD, art. 8º, § 2º (o ônus da prova é do controlador) |
| Registros de acesso (Marco Civil, art. 15) | Não se aplica: o controlador é pessoa natural sem fins econômicos | O art. 15 vale para pessoa jurídica com fins econômicos; ordem judicial e requerimento cautelar (§§ 1º e 2º) continuam possíveis. |
| Minimização (Decreto 8.771/2016, art. 13, § 2º) | Menor retenção possível; IP de visitantes só em memória | Prazos na seção 4 |
| Dados pessoais de terceiros publicados pela Câmara | Tratados para transparência e controle social (LGPD, art. 7º, §§ 3º e 7º; LAI) | Fornecedores com CPF fora do sitemap, das prévias e dos feeds, e CPF mascarado nos downloads (decisão D-4 de `spec-circulacao.md`) |
| Transferência internacional | Art. 33, II, "b": cláusulas-padrão da Res. 19/2024 | Pendente de confirmação nos contratos dos operadores (seção 6) |
| Foro | Domicílio do usuário | Favorável ao usuário e compatível com o CDC |
| Publicação de estatísticas do público | Só grupos com 5 contas ou mais; menores somados em "Outros" | `ConsultarPublicoUsecase.MINIMO`, `GruposPublicados` |
| Base legal dos alertas | Consentimento (art. 7º, I), dado ao seguir cada item; revogável em Minha conta e pelo link de um clique de cada e-mail | Opt-in por item, como a especificação (2.6) previa; o envio é dispensável para a conta existir |
| Relatórios com IA | O NexoPúblico não é controlador nem operador da chamada à Anthropic: ela sai do navegador do usuário, com a chave e a conta dele | A chave nunca chega ao servidor (`lib/relatorio/provedor.ts`); só dados públicos, sem lançamentos individuais, vão ao navegador (`/relatorios/dados`) |
| Métricas de uso | Mesmo consentimento e mesmo limiar das estatísticas do público; funcionalidade com menos de 5 contas não é publicada | `ConsultarPublicoUsecase` (`AcaoConta`) |

## 4. O que os documentos afirmam e onde está no sistema

Cada afirmação dos documentos deve continuar verdadeira. Ao mudar o código abaixo, revisar o texto.

| Afirmação (cláusula da Política) | Implementação |
|---|---|
| Dados da conta: nome, e-mail, nascimento, UF, perfil, senha em resumo irreversível, sessões, IP de tentativas, registros de envio, aceite (3) | `V9__contas.sql`, `V10__perfil_usuario.sql`, `V11__aceite_e_publico.sql`; senha em Argon2id (`HashSenhaArgon2`) |
| Alertas, relatórios salvos e chaves de API (3) | `V12__alertas.sql`, `V13__relatorios.sql`, `V14__chaves_api.sql` (chave só como SHA-256 e prefixo) |
| CPF de fornecedor fora do sitemap, das prévias e dos feeds; mascarado nos downloads (4) | `spec-circulacao.md`, decisão D-4 |
| Alertas com consentimento, revogável no e-mail (5) | `SeguirUsecase`; `DescadastrarUsecase` e `TokenDescadastro`; cabeçalhos `List-Unsubscribe` em `EnvioEmailSmtp`; página `/descadastro` |
| Estatísticas e métricas de uso só com grupos de 5 ou mais (5) | `ConsultarPublicoUsecase`, `GruposPublicados`; `GET /api/sobre/publico` |
| Conta somente a partir de 18 anos (6) | `PoliticaPerfil.IDADE_MINIMA`; `app/lib/perfil.ts` (`IDADE_MINIMA`) |
| Operadores: Hetzner Online GmbH (UE), Sendinblue SAS/Brevo (França), Cloudflare, Inc. (EUA) (7) | Decisões D-1 a D-3 de `spec-contas-ia-infra.md`; `implantacao/` |
| Relatórios com IA: chamada do navegador à Anthropic, com a chave do usuário; nada salvo sem pedido (8) | `app/lib/relatorio/provedor.ts`; CSP de `/relatorios` no `Caddyfile`; `SalvarRelatorioUsecase` (só a origem dos dados) |
| Único cookie `__Host-nexo_sessao`, 30 dias renovados; chave da Anthropic só no armazenamento do navegador (10) | `app/lib/conta.server.ts`; `SessoesConta.VALIDADE`; `app/routes/relatorios.tsx` (`sessionStorage`, ou `localStorage` com "Lembrar") |
| Cadastro não confirmado e códigos: até 24 h; sessões: 7 dias após expirar; IP de tentativas: 1 dia; registros de envio: 90 dias (11) | `LimparContasUsecase`, agendado em `LimpezaContas` (04:30) |
| Itens seguidos, relatórios e chaves: até a remoção pelo usuário ou a exclusão da conta (11) | `ON DELETE CASCADE` em V12, V13 e V14 |
| Inatividade de 12 meses, aviso 30 dias antes da exclusão (11) | `LimparContasUsecase.INATIVIDADE`, `PRAZO_APOS_AVISO` |
| Exclusão imediata a pedido; registros de envio desvinculados (11) | `ConfirmarExclusaoUsecase`; `ON DELETE CASCADE` e `ON DELETE SET NULL` (V9) |
| Cópias de segurança cifradas, até 14 dias (11, 12) | `implantacao/README.md`, seção 7 (`find -mtime +14`; `rclone crypt` no R2, `--min-age 14d`) |
| Senhas, sessões, códigos e chaves de API só em resumo; verificação de senhas vazadas sem enviar a senha; limite de tentativas (12) | `HashSenhaArgon2`, `CodigoVerificacao`, `ChaveApiGerada`, `PwnedPasswordsCliente` (k-anonimato), `LimitesConta`, `EntrarUsecase` |
| Exportação, correção e exclusão em Minha conta (13) | `/conta/dados`, `/conta/perfil`; `ExportarDadosContaUsecase` e `ContaInternaController.exportar` (inclui alertas, relatórios e chaves) |
| Novo aceite quando a versão muda (14) | `PoliticaPrivacidade`, `AtualizarPerfilUsecase`, `contaIncompleta` no frontend |

## 5. Pontos para a revisão jurídica

1. Consentimento como base legal combinado com perfil obrigatório para ter conta (art. 9º, § 3º): avaliar se
   execução de contrato ou legítimo interesse seria mais adequada para algum dos dados.
2. Enquadramento do controlador (pessoa natural) como agente de pequeno porte e a dispensa de encarregado.
3. Afirmação de que o art. 15 do Marco Civil não se aplica.
4. Tratamento de CPF de fornecedores pessoas naturais exibido no site (a base de download já o mascara).
5. Cláusulas de limitação de responsabilidade frente ao CDC, inclusive quanto ao texto gerado por modelos de
   linguagem e às cobranças do provedor de IA.
6. Enquadramento da funcionalidade de relatórios com IA: a afirmação de que o NexoPúblico não é controlador nem
   operador da chamada que o navegador do usuário faz à Anthropic com a chave dele.

## 6. Pendências legais

Acompanhadas em `docs/pendencias.md`:
- revisão jurídica dos dois documentos antes de ligar as contas em produção;
- confirmar que os contratos de tratamento (DPA) da Hetzner, do Brevo e do Cloudflare incorporam as cláusulas-padrão
  da Res. CD/ANPD 19/2024, ou firmá-las; até lá, a cláusula 9 da Política não corresponde aos fatos;
- manter o registro simplificado das operações de tratamento (Res. CD/ANPD 2/2022).
