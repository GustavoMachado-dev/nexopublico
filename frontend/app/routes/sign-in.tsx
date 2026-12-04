/**
 * Account sign-in with e-mail and password.
 *
 * @module ~/routes/sign-in
 * @layer presentation
 * @route /entrar
 */
import { Form, Link, redirect, useSearchParams } from "react-router";
import type { Route } from "./+types/sign-in";
import { SubmitButton, EmailField, PasswordField, AccountCard, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import {
  field,
  readForm,
  callAccount,
  sessionCookie,
  requireAccounts,
  requireSameOrigin,
  problemMessage,
  requestOrigin,
  requestUser,
  safeReturnTo,
} from "~/lib/account.server";
import { incompleteAccount, type OpenSession } from "~/types/account";

/** Notices coming from other pages (?aviso=). */
const WARNINGS: Record<string, string> = {
  "senha-trocada": "Senha alterada.",
  "conta-excluida": "Conta excluída.",
  saiu: "Sessão encerrada.",
};

export async function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  if (await requestUser(request)) throw redirect(safeReturnTo(new URL(request.url).searchParams.get("volta")));
  return null;
}

export async function action({ request }: Route.ActionArgs) {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const email = field(f, "email");
  const r = await callAccount<OpenSession>("/entrada", { email, senha: field(f, "senha"), ...requestOrigin(request) });
  if (!r.ok) return { error: problemMessage(r.problem), email };
  const returnTo = safeReturnTo(field(f, "volta"));
  // Account without a profile or without acceptance of the current terms: complete it before moving on.
  const destination = incompleteAccount(r.data.usuario) ? `/conta/perfil?volta=${encodeURIComponent(returnTo)}` : returnTo;
  return redirect(destination, { headers: { "Set-Cookie": sessionCookie(r.data.sessao) } });
}

export default function SignIn({ actionData }: Route.ComponentProps) {
  const [search] = useSearchParams();
  const warning = WARNINGS[search.get("aviso") ?? ""];

  return (
    <>
      <PageMeta title="Entrar" index={false} />
      <AccountCard
        panel
        title="Entrar"
        footer={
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
          {warning && !actionData && <AccountMessage tone="warning">{warning}</AccountMessage>}
          {actionData?.error && <AccountMessage tone="error">{actionData.error}</AccountMessage>}
          <input type="hidden" name="volta" value={search.get("volta") ?? ""} />
          <EmailField value={actionData?.email} />
          <PasswordField />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <SubmitButton>Entrar</SubmitButton>
            <Link to="/recuperar-senha" className="link text-sm">
              Recuperar senha
            </Link>
          </div>
        </Form>
      </AccountCard>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
