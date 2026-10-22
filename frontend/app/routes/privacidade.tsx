import { Link, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao, TituloPagina } from "~/components/ui";
import { data } from "~/lib/formato";
import { VERSAO_TERMOS } from "~/lib/termos";

/*
 * Política de privacidade. Cada item corresponde a um dado guardado de fato (esquema conta, V9 e V10;
 * LimpezaContas; lib/visitas.server.ts). Ao mudar o que é guardado, mudar este texto.
 */

const DADOS_CONTA = [
  ["Nome completo, data de nascimento, UF de residência e perfil de uso", "Estatísticas agregadas sobre o público do site"],
  ["E-mail", "Acesso à conta e comunicações sobre ela"],
  ["Senha", "Acesso à conta (armazenada de forma irreversível)"],
  ["Dispositivos conectados e datas de acesso", "Manter a sessão e permitir desconectar dispositivos"],
  ["Endereço IP em tentativas de acesso", "Segurança da conta"],
  ["Data e versão do aceite dos termos", "Comprovação do consentimento"],
];

export default function Privacidade() {
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  const contas = raiz?.contas ?? false;
  return (
    <div className="mx-auto flex max-w-4xl flex-col gap-5">
      <MetaPagina titulo="Política de privacidade" descricao="Dados pessoais tratados pelo NexoPúblico, finalidades, prazos e direitos dos titulares." />
      <TituloPagina titulo="Política de privacidade" descricao={`Versão de ${data(VERSAO_TERMOS)}.`} />

      <Secao titulo="Controlador">
        <p className="text-sm">NexoPúblico, projeto mantido por Gustavo Machado.</p>
      </Secao>

      <Secao titulo="Navegação no site">
        <ul className="list-disc space-y-1.5 pl-5 text-sm">
          <li>A navegação não exige cadastro e não utiliza cookies.</li>
          <li>O endereço IP é utilizado de forma transitória para segurança e para a contagem agregada de visitas, sem armazenamento.</li>
          <li>Não são utilizadas ferramentas de análise ou de publicidade de terceiros.</li>
        </ul>
      </Secao>

      {contas ? (
        <>
          <Secao titulo="Dados da conta">
            <div className="-mx-4 overflow-x-auto px-4">
              <table className="w-full min-w-[560px] text-left text-sm">
                <thead>
                  <tr className="rotulo border-b border-slate-200 dark:border-slate-800">
                    <th className="py-2 pr-4 font-medium">Dado</th>
                    <th className="py-2 font-medium">Finalidade</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {DADOS_CONTA.map(([dado, uso]) => (
                    <tr key={dado} className="align-top">
                      <td className="py-2 pr-4">{dado}</td>
                      <td className="suave py-2">{uso}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Secao>

          <Secao titulo="Base legal e uso dos dados">
            <ul className="list-disc space-y-1.5 pl-5 text-sm">
              <li>O tratamento se baseia no consentimento do titular (LGPD, art. 7º, I), registrado no cadastro.</li>
              <li>As estatísticas de público são divulgadas apenas de forma agregada, sem identificação de pessoas.</li>
              <li>Os dados não são vendidos nem compartilhados, exceto com o provedor de envio de e-mails, para as comunicações da conta.</li>
            </ul>
          </Secao>

          <Secao titulo="Cookies">
            <p className="text-sm">Ao entrar na conta, um único cookie de sessão é utilizado para manter o acesso. Ele é removido ao sair.</p>
          </Secao>

          <Secao titulo="Retenção">
            <p className="text-sm">
              Os dados são mantidos enquanto a conta existir. O registro do aceite destes termos é mantido pelo mesmo período. Contas sem acesso por 12 meses são excluídas, com aviso prévio por e-mail.
            </p>
          </Secao>

          <Secao titulo="Direitos do titular">
            <p className="text-sm">
              Em{" "}
              <Link to="/conta/dados" className="link">
                Minha conta
              </Link>{" "}
              é possível consultar, corrigir e exportar os dados, além de excluir a conta a qualquer momento.
            </p>
          </Secao>
        </>
      ) : (
        <Secao titulo="Contas">
          <p className="text-sm">O site não oferece contas de usuário e não coleta dados cadastrais.</p>
        </Secao>
      )}

      {raiz?.emailPrivacidade && (
        <Secao titulo="Contato">
          <p className="text-sm">
            Solicitações sobre dados pessoais:{" "}
            <a href={`mailto:${raiz.emailPrivacidade}`} className="link">
              {raiz.emailPrivacidade}
            </a>
            .
          </p>
        </Secao>
      )}
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
