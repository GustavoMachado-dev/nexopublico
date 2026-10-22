import { Link, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao, TituloPagina } from "~/components/ui";

/*
 * O que o site guarda sobre quem o visita e sobre quem tem conta. Cada item corresponde a uma tabela ou a um
 * registro do código (esquema conta, V9__contas.sql; LimpezaContas; lib/visitas.server.ts). Ao mudar o que é
 * guardado, mudar este texto.
 */

const DADOS_CONTA = [
  ["E-mail", "Entrar, enviar códigos e avisos da conta.", "Até a exclusão da conta."],
  [
    "Nome completo, data de nascimento, UF e perfil de uso (estudante, pesquisador, jornalista...)",
    "Métricas agregadas de quem usa os dados (abaixo). O nome aparece só para você, em Minha conta.",
    "Até a exclusão da conta; podem ser trocados em Minha conta › Perfil.",
  ],
  ["Senha", "Guardada só como hash Argon2id (não é possível recuperar a senha a partir dele).", "Até a exclusão ou a troca."],
  ["Datas de criação, da última entrada e da última troca de senha", "Excluir contas sem uso (abaixo).", "Até a exclusão da conta."],
  ["Sessões: hash do token, datas e a descrição do navegador (ex.: “Firefox em Linux”)", "Manter você conectado e listar as sessões em Minha conta.", "30 dias sem uso, mais 7 dias até a limpeza."],
  ["Códigos de verificação (como HMAC-SHA-256, nunca em claro)", "Confirmar cadastro, senha nova, troca de e-mail e exclusão.", "10 minutos de validade; apagados em 24 horas."],
  ["Tentativas de senha: conta e endereço IP (IPv4, ou o prefixo /64 no IPv6)", "Limitar tentativas de adivinhar senhas.", "1 dia."],
  ["Registros de envio de e-mail: tipo, data e situação (sem o conteúdo)", "Respeitar o limite diário de envios.", "90 dias; sem identificação da conta depois da exclusão."],
];

export default function Privacidade() {
  const contas = useRouteLoaderData<typeof rootLoader>("root")?.contas ?? false;
  return (
    <div className="mx-auto flex max-w-4xl flex-col gap-5">
      <MetaPagina titulo="Dados guardados e cookies" descricao="O que o NexoPúblico guarda sobre visitantes e contas, por quanto tempo e para quê." />
      <TituloPagina
        titulo="Dados guardados e cookies"
        descricao="O que o NexoPúblico guarda sobre quem visita o site e sobre quem tem conta, para quê e por quanto tempo."
      />

      <Secao titulo="Visitantes sem conta">
        <ul className="list-disc space-y-1.5 pl-5 text-sm">
          <li>Nenhum cookie. A preferência de tema (claro ou escuro) fica no armazenamento local do navegador e não é enviada ao servidor.</li>
          <li>O endereço IP é usado em memória para limitar o número de páginas e de consultas por minuto; não é gravado.</li>
          <li>
            Cada página aberta conta uma visita. Para reconhecer o navegador dentro do dia, o servidor calcula SHA-256(sal + IP + User-Agent); o sal
            fica só na memória e é descartado à meia-noite, e o IP não é guardado. Quando a visita vem de um link em outro site, guarda-se só o endereço (host) desse site. O rodapé e a página{" "}
            <Link to="/sobre#visitas" className="link">
              Sobre
            </Link>{" "}
            publicam só totais.
          </li>
          <li>Nenhuma ferramenta de análise ou de publicidade de terceiros. As fontes vêm do Google Fonts e as fotos dos deputados, do site da Câmara.</li>
        </ul>
      </Secao>

      {contas ? (
        <>
          <Secao titulo="Quem tem conta" descricao="A conta é opcional. Todos os dados do site continuam abertos sem ela.">
            <div className="-mx-4 overflow-x-auto px-4">
              <table className="w-full min-w-[640px] text-left text-sm">
                <thead>
                  <tr className="rotulo border-b border-slate-200 dark:border-slate-800">
                    <th className="py-2 pr-4 font-medium">Dado</th>
                    <th className="py-2 pr-4 font-medium">Para quê</th>
                    <th className="py-2 font-medium">Por quanto tempo</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {DADOS_CONTA.map(([dado, uso, prazo]) => (
                    <tr key={dado} className="align-top">
                      <td className="py-2 pr-4">{dado}</td>
                      <td className="suave py-2 pr-4">{uso}</td>
                      <td className="suave py-2">{prazo}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Secao>

          <Secao titulo="Métricas de uso">
            <ul className="list-disc space-y-1.5 pl-5 text-sm">
              <li>
                Base legal: consentimento (LGPD, art. 7º, I), dado ao marcar a concordância no cadastro. Retirar o consentimento é excluir a conta, a
                qualquer momento.
              </li>
              <li>
                O que é contado: as contas, por UF, faixa etária (calculada da data de nascimento) e perfil de uso; e, quando o site tiver funções que
                dependem da conta (relatórios, alertas), o uso dessas funções, pelos mesmos grupos. As páginas abertas não são associadas à conta.
              </li>
              <li>
                O que é publicado: só totais por grupo, e só grupos com pelo menos 5 contas; um grupo menor entra em “outros”. Nome, e-mail e data de
                nascimento nunca são publicados nem compartilhados.
              </li>
            </ul>
          </Secao>

          <Secao titulo="Cookie da sessão">
            <p className="text-sm">
              Quem entra na conta recebe um único cookie, <code className="font-mono text-xs">__Host-nexo_sessao</code>: HttpOnly (scripts da página não
              o leem), Secure (só por HTTPS) e SameSite=Lax (não é enviado em formulários de outros sites). Ele guarda um token aleatório; o servidor
              guarda só o hash desse token. Sair apaga o cookie e encerra a sessão.
            </p>
          </Secao>

          <Secao titulo="Contas sem uso, senhas vazadas e serviços externos">
            <ul className="list-disc space-y-1.5 pl-5 text-sm">
              <li>Uma conta sem entrada há 12 meses recebe um aviso por e-mail e é excluída 30 dias depois, se ninguém entrar nela.</li>
              <li>
                Ao criar ou trocar a senha, os 5 primeiros caracteres do hash SHA-1 dela são consultados no serviço Pwned Passwords (k-anonimato): nem a
                senha nem o hash completo saem do servidor.
              </li>
              <li>Os e-mails da conta são enviados por um serviço de envio de e-mails (SMTP), que recebe o endereço e o texto de cada mensagem.</li>
            </ul>
          </Secao>

          <Secao titulo="Seus direitos (LGPD)">
            <p className="text-sm">
              Em{" "}
              <Link to="/conta/dados" className="link">
                Minha conta › Dados e privacidade
              </Link>
              , você exporta todos os dados da conta em JSON, troca o e-mail e exclui a conta. A exclusão apaga os dados na hora.
            </p>
          </Secao>
        </>
      ) : (
        <Secao titulo="Contas">
          <p className="text-sm">Este site não tem contas de usuário no momento: não guarda e-mails nem senhas.</p>
        </Secao>
      )}
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
