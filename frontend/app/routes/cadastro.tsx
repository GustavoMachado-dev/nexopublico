import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/cadastro";
import { BotaoEnviar, CampoCodigo, CampoEmail, CampoSenha, CartaoConta, MensagemConta } from "~/components/conta";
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
} from "~/lib/conta.server";
import type { SessaoAberta } from "~/types/conta";

/*
 * Cadastro em duas etapas na mesma página: e-mail e senha; depois o código de 6 dígitos enviado ao e-mail. A conta
 * só existe depois do código. Se o e-mail já tem conta, a resposta é a mesma (o aviso vai para o e-mail), para a
 * página não revelar quem tem conta.
 */

type Resposta = { etapa: "dados" | "codigo"; email: string; erro?: string };

export async function loader({ request }: Route.LoaderArgs) {
  exigirContas();
  if (await usuarioDaRequisicao(request)) throw redirect("/conta");
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta | Response> {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const email = campo(f, "email");
  if (campo(f, "intencao") === "confirmar") {
    const r = await chamarConta<SessaoAberta>("/cadastro/confirmar", { email, codigo: campo(f, "codigo").trim(), ...origemDoPedido(request) });
    if (!r.ok) return { etapa: "codigo", email, erro: mensagemDoProblema(r.problema) };
    return redirect("/conta?aviso=bem-vindo", { headers: { "Set-Cookie": cookieSessao(r.dados.sessao) } });
  }
  const senha = campo(f, "senha");
  if (senha !== campo(f, "senha2")) return { etapa: "dados", email, erro: "As duas senhas não são iguais." };
  const r = await chamarConta("/cadastro", { email, senha, ip: origemDoPedido(request).ip });
  if (!r.ok) return { etapa: "dados", email, erro: mensagemDoProblema(r.problema) };
  return { etapa: "codigo", email };
}

export default function Cadastro({ actionData }: Route.ComponentProps) {
  const r = actionData as Resposta | undefined;
  return (
    <>
      <MetaPagina titulo="Criar conta" indexar={false} />
      {r?.etapa === "codigo" ? (
        <CartaoConta
          titulo="Confirme o e-mail"
          descricao={
            <>
              Se <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong> ainda não tem conta, enviamos um código de 6 dígitos para
              ele. Confira também a caixa de spam.
            </>
          }
          rodape={
            <p>
              Não recebeu?{" "}
              <Link to="/cadastro" reloadDocument className="link">
                Começar de novo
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
            <div>
              <BotaoEnviar>Confirmar e entrar</BotaoEnviar>
            </div>
          </Form>
        </CartaoConta>
      ) : (
        <CartaoConta
          titulo="Criar conta"
          descricao="A conta é opcional: todos os dados do site continuam abertos sem ela. Guardamos só o e-mail e o hash da senha."
          rodape={
            <>
              <p>
                Já tem conta?{" "}
                <Link to="/entrar" className="link">
                  Entrar
                </Link>
              </p>
              <p>
                <Link to="/privacidade" className="link">
                  Dados guardados e cookies
                </Link>
              </p>
            </>
          }
        >
          <Form method="post" className="flex flex-col gap-4">
            {r?.erro && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
            <CampoEmail valor={r?.email} />
            <CampoSenha nova />
            <CampoSenha nome="senha2" rotulo="Repita a senha" nova ajuda={null} />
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
