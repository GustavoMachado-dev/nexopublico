import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/recuperar-senha";
import { SubmitButton, CodeField, EmailField, PasswordField, AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { field, readForm, callAccount, clearedSessionCookie, requireAccounts, requireSameOrigin, problemMessage, requestOrigin } from "~/lib/conta.server";

/*
 * New password in two steps: the e-mail; then the code sent to it and the new password. The first step responds the
 * same whether or not the e-mail has an account. The change ends all sessions (including this browser's, if any).
 */

type ActionReply = { etapa: "email" | "codigo"; email: string; erro?: string };

export function loader() {
  requireAccounts();
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const email = field(f, "email");
  if (field(f, "intencao") === "confirmar") {
    const newPasswordValue = field(f, "senha");
    if (newPasswordValue !== field(f, "senha2")) return { etapa: "codigo", email, erro: "As duas senhas não são iguais." };
    const r = await callAccount("/senha/recuperar/confirmar", { email, codigo: field(f, "codigo").trim(), novaSenha: newPasswordValue });
    if (!r.ok) return { etapa: "codigo", email, erro: problemMessage(r.problema) };
    return redirect("/entrar?aviso=senha-trocada", { headers: { "Set-Cookie": clearedSessionCookie() } });
  }
  const r = await callAccount("/senha/recuperar", { email, ip: requestOrigin(request).ip });
  if (!r.ok) return { etapa: "email", email, erro: problemMessage(r.problema) };
  return { etapa: "codigo", email };
}

export default function RecoverPassword({ actionData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  return (
    <>
      <PageMeta titulo="Recuperar a senha" indexar={false} />
      {r?.etapa === "codigo" ? (
        <AccountCard
          painel
          titulo="Nova senha"
          descricao={
            <>
              Caso exista uma conta associada a <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>, um código de verificação foi
              enviado.
            </>
          }
          rodape={
            <p>
              <Link to="/recuperar-senha" reloadDocument className="link">
                Solicitar novo código
              </Link>
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4">
            {r.erro && <AccountMessage tom="erro">{r.erro}</AccountMessage>}
            <input type="hidden" name="intencao" value="confirmar" />
            <input type="hidden" name="email" value={r.email} />
            <CodeField />
            <PasswordField rotulo="Nova senha" nova />
            <PasswordField nome="senha2" rotulo="Confirmar nova senha" nova />
            <div>
              <SubmitButton>Salvar nova senha</SubmitButton>
            </div>
          </Form>
        </AccountCard>
      ) : (
        <AccountCard
          painel
          titulo="Recuperar senha"
          descricao="Informe o e-mail cadastrado para receber um código de verificação."
          rodape={
            <p>
              <Link to="/entrar" className="link">
                Voltar para Entrar
              </Link>
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4">
            {r?.erro && <AccountMessage tom="erro">{r.erro}</AccountMessage>}
            <EmailField valor={r?.email} />
            <div>
              <SubmitButton>Enviar código</SubmitButton>
            </div>
          </Form>
        </AccountCard>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
