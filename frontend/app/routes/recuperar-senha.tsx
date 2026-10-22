import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/recuperar-senha";
import { BotaoEnviar, CampoCodigo, CampoEmail, CampoSenha, CartaoConta, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { campo, lerFormulario, chamarConta, cookieSessaoApagado, exigirContas, exigirMesmaOrigem, mensagemDoProblema, origemDoPedido } from "~/lib/conta.server";

/*
 * Senha nova em duas etapas: o e-mail; depois o código enviado a ele e a senha nova. A primeira etapa responde
 * igual para e-mail com e sem conta. A troca encerra todas as sessões (inclusive a deste navegador, se houver).
 */

type Resposta = { etapa: "email" | "codigo"; email: string; erro?: string };

export function loader() {
  exigirContas();
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta | Response> {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const email = campo(f, "email");
  if (campo(f, "intencao") === "confirmar") {
    const novaSenha = campo(f, "senha");
    if (novaSenha !== campo(f, "senha2")) return { etapa: "codigo", email, erro: "As duas senhas não são iguais." };
    const r = await chamarConta("/senha/recuperar/confirmar", { email, codigo: campo(f, "codigo").trim(), novaSenha });
    if (!r.ok) return { etapa: "codigo", email, erro: mensagemDoProblema(r.problema) };
    return redirect("/entrar?aviso=senha-trocada", { headers: { "Set-Cookie": cookieSessaoApagado() } });
  }
  const r = await chamarConta("/senha/recuperar", { email, ip: origemDoPedido(request).ip });
  if (!r.ok) return { etapa: "email", email, erro: mensagemDoProblema(r.problema) };
  return { etapa: "codigo", email };
}

export default function RecuperarSenha({ actionData }: Route.ComponentProps) {
  const r = actionData as Resposta | undefined;
  return (
    <>
      <MetaPagina titulo="Recuperar a senha" indexar={false} />
      {r?.etapa === "codigo" ? (
        <CartaoConta
          titulo="Crie a senha nova"
          descricao={
            <>
              Se <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong> tem conta, enviamos um código de 6 dígitos para ele. Confira
              também a caixa de spam.
            </>
          }
          rodape={
            <p>
              Não recebeu?{" "}
              <Link to="/recuperar-senha" reloadDocument className="link">
                Pedir de novo
              </Link>{" "}
              (um código novo pode ser pedido a cada minuto).
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4">
            {r.erro && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
            <input type="hidden" name="intencao" value="confirmar" />
            <input type="hidden" name="email" value={r.email} />
            <CampoCodigo />
            <CampoSenha rotulo="Senha nova" nova />
            <CampoSenha nome="senha2" rotulo="Repita a senha nova" nova ajuda={null} />
            <div>
              <BotaoEnviar>Trocar a senha</BotaoEnviar>
            </div>
          </Form>
        </CartaoConta>
      ) : (
        <CartaoConta
          titulo="Recuperar a senha"
          descricao="Enviamos um código de 6 dígitos para o e-mail da conta. Com ele, você cria uma senha nova."
          rodape={
            <p>
              Lembrou?{" "}
              <Link to="/entrar" className="link">
                Entrar
              </Link>
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4">
            {r?.erro && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
            <CampoEmail valor={r?.email} />
            <div>
              <BotaoEnviar>Enviar código</BotaoEnviar>
            </div>
          </Form>
        </CartaoConta>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
