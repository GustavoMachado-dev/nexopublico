import { Link, redirect } from "react-router";
import type { Route } from "./+types/seguir";
import { CartaoConta, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { campo, chamarConta, exigirContas, exigirMesmaOrigem, lerFormulario, mensagemDoProblema, tokenDaSessao, usuarioDaRequisicao, voltaSegura } from "~/lib/conta.server";

/*
 * Seguir e deixar de seguir (botão BotaoSeguir das páginas de deputado, proposição, tema e votações). Só POST.
 * Volta à página de origem; sem sessão, passa por /entrar e volta. Um erro (item inexistente, limite) é mostrado
 * aqui, com o link de volta.
 */

export function loader() {
  throw redirect("/conta/seguindo");
}

export async function action({ request }: Route.ActionArgs) {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const volta = voltaSegura(campo(f, "volta"));
  const token = tokenDaSessao(request);
  if (!token || !(await usuarioDaRequisicao(request))) throw redirect(`/entrar?volta=${encodeURIComponent(volta)}`);
  const caminho = campo(f, "acao") === "deixar" ? "/deixar-de-seguir" : "/seguir";
  const r = await chamarConta(caminho, { sessao: token, tipo: campo(f, "tipo"), alvo: campo(f, "alvo") });
  if (r.ok) throw redirect(volta);
  return { erro: mensagemDoProblema(r.problema), volta };
}

export default function Seguir({ actionData }: Route.ComponentProps) {
  return (
    <>
      <MetaPagina titulo="Seguir" indexar={false} />
      <CartaoConta titulo="Não foi possível seguir">
        <MensagemConta tom="erro">{actionData?.erro ?? "Tente de novo."}</MensagemConta>
        <div className="mt-4 flex flex-wrap gap-3 text-sm">
          <Link to={actionData?.volta ?? "/"} className="link">
            Voltar
          </Link>
          <Link to="/conta/seguindo" className="link">
            Itens seguidos
          </Link>
        </div>
      </CartaoConta>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
