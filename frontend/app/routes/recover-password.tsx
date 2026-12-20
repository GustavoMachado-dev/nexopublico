/**
 * New password in two steps: the e-mail; then the code sent to it and the new password. The first step responds the
 * same whether or not the e-mail has an account. The change ends all sessions (including this browser's, if any).
 * With Turnstile on, the first step only reaches the backend after the challenge (lib/turnstile.server).
 *
 * @module ~/routes/recover-password
 * @layer presentation
 * @route /recuperar-senha
 */
import { useEffect } from "react";
import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/recover-password";
import {
  SubmitButton,
  CodeField,
  EmailField,
  PasswordField,
  AccountCard,
  AccountMessage,
  useErrorFocus,
  verificationCode,
} from "~/components/account";
import { focusHeading } from "~/components/states";
import { PageMeta } from "~/components/sharing";
import { HumanCheck } from "~/components/turnstile";
import {
  field,
  readForm,
  callAccount,
  clearedSessionCookie,
  requireAccounts,
  requireSameOrigin,
  problemMessage,
  requestOrigin,
} from "~/lib/account.server";
import { passedTurnstile, turnstileSiteKey, TURNSTILE_ERROR } from "~/lib/turnstile.server";

/** `code` and `field` only when the new passwords differ: the typed code stays, and the confirmation is marked. */
type ActionReply = { step: "email" | "code"; email: string; error?: string; code?: string; field?: "senha2" };

export function loader() {
  requireAccounts();
  return { turnstileKey: turnstileSiteKey() };
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const email = field(f, "email");
  if (field(f, "intencao") === "confirmar") {
    const newPasswordValue = field(f, "senha");
    const code = verificationCode(field(f, "codigo"));
    if (newPasswordValue !== field(f, "senha2")) return { step: "code", email, code, field: "senha2", error: "As duas senhas não são iguais." };
    const r = await callAccount("/senha/recuperar/confirmar", { email, codigo: code, novaSenha: newPasswordValue });
    if (!r.ok) return { step: "code", email, error: problemMessage(r.problem) };
    return redirect("/entrar?aviso=senha-trocada", { headers: { "Set-Cookie": clearedSessionCookie() } });
  }
  if (!(await passedTurnstile(f))) return { step: "email", email, error: TURNSTILE_ERROR };
  const r = await callAccount("/senha/recuperar", { email, ip: requestOrigin(request).ip });
  if (!r.ok) return { step: "email", email, error: problemMessage(r.problem) };
  return { step: "code", email };
}

export default function RecoverPassword({ actionData, loaderData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  const form = useErrorFocus(r, !!r?.error);
  // Moving on to the code step: the focus goes to its title.
  useEffect(() => {
    if (r?.step === "code" && !r.error) focusHeading();
  }, [r]);

  return (
    <>
      <PageMeta title="Recuperar a senha" index={false} />
      {r?.step === "code" ? (
        <AccountCard
          panel
          title="Nova senha"
          description={
            <>
              Caso exista uma conta associada a <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>, um código de
              verificação foi enviado.
            </>
          }
          footer={
            <p>
              <Link to="/recuperar-senha" reloadDocument className="link">
                Solicitar novo código
              </Link>
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4" ref={form}>
            {r.error && !r.field && <AccountMessage tone="error">{r.error}</AccountMessage>}
            <input type="hidden" name="intencao" value="confirmar" />
            <input type="hidden" name="email" value={r.email} />
            <CodeField value={r.code} />
            <PasswordField label="Nova senha" newOne />
            <PasswordField name="senha2" label="Confirmar nova senha" newOne error={r.field === "senha2" ? r.error : undefined} />
            <div>
              <SubmitButton>Salvar nova senha</SubmitButton>
            </div>
          </Form>
        </AccountCard>
      ) : (
        <AccountCard
          panel
          title="Recuperar senha"
          description="Informe o e-mail cadastrado para receber um código de verificação."
          footer={
            <p>
              <Link to="/entrar" className="link">
                Voltar para Entrar
              </Link>
            </p>
          }
        >
          <Form method="post" className="flex flex-col gap-4" ref={form}>
            {r?.error && <AccountMessage tone="error">{r.error}</AccountMessage>}
            <EmailField value={r?.email} />
            <HumanCheck siteKey={loaderData?.turnstileKey ?? null} />
            <div>
              <SubmitButton>Enviar código</SubmitButton>
            </div>
          </Form>
        </AccountCard>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
