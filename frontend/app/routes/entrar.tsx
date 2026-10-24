import { Form, Link, redirect, useSearchParams } from "react-router";
import type { Route } from "./+types/entrar";
import { BotaoEnviar, CampoEmail, CampoSenha, CartaoConta, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import {
  campo,
  lerFormulario,
  chamarConta,
  cookieSessao,
  exigirContas,
  exigirMesmaOrigem,
  mensagemDoProblema,
  origemDoPedido,
  usuarioDaRequisicao,
  voltaSegura,
} from "~/lib/conta.server";
import { contaIncompleta, type SessaoAberta } from "~/types/conta";

/** Avisos vindos de outras páginas (?aviso=). */
const AVISOS: Record<string, string> = {
  "senha-trocada": "Senha alterada.",
  "conta-excluida": "Conta excluída.",
  saiu: "Sessão encerrada.",
};

export async function loader({ request }: Route.LoaderArgs) {
  exigirContas();
  if (await usuarioDaRequisicao(request)) throw redirect(voltaSegura(new URL(request.url).searchParams.get("volta")));
  return null;
}

export async function action({ request }: Route.ActionArgs) {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const email = campo(f, "email");
  const r = await chamarConta<SessaoAberta>("/entrada", { email, senha: campo(f, "senha"), ...origemDoPedido(request) });
  if (!r.ok) return { erro: mensagemDoProblema(r.problema), email };
  const volta = voltaSegura(campo(f, "volta"));
  // Conta sem perfil ou sem o aceite dos termos vigentes: completa antes de seguir.
  const destino = contaIncompleta(r.dados.usuario) ? `/conta/perfil?volta=${encodeURIComponent(volta)}` : volta;
  return redirect(destino, { headers: { "Set-Cookie": cookieSessao(r.dados.sessao) } });
}

export default function Entrar({ actionData }: Route.ComponentProps) {
  const [busca] = useSearchParams();
  const aviso = AVISOS[busca.get("aviso") ?? ""];
  return (
    <>
      <MetaPagina titulo="Entrar" indexar={false} />
      <CartaoConta
        painel
        titulo="Entrar"
        rodape={
          <>
            <p>
              Não possui conta?{" "}
              <Link to="/cadastro" className="link">
                Criar conta
              </Link>
            </p>
          </>
        }
      >
        <Form method="post" className="flex flex-col gap-4">
          {aviso && !actionData && <MensagemConta tom="aviso">{aviso}</MensagemConta>}
          {actionData?.erro && <MensagemConta tom="erro">{actionData.erro}</MensagemConta>}
          <input type="hidden" name="volta" value={busca.get("volta") ?? ""} />
          <CampoEmail valor={actionData?.email} />
          <CampoSenha />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <BotaoEnviar>Entrar</BotaoEnviar>
            <Link to="/recuperar-senha" className="link text-sm">
              Recuperar senha
            </Link>
          </div>
        </Form>
      </CartaoConta>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
