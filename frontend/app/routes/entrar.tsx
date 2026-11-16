import { Form, Link, redirect, useSearchParams } from "react-router";
import type { Route } from "./+types/entrar";
import { SubmitButton, EmailField, PasswordField, AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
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
} from "~/lib/conta.server";
import { incompleteAccount, type OpenSession } from "~/types/conta";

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
  if (!r.ok) return { erro: problemMessage(r.problema), email };
  const returnTo = safeReturnTo(field(f, "volta"));
  // Account without a profile or without acceptance of the current terms: complete it before moving on.
  const destination = incompleteAccount(r.dados.usuario) ? `/conta/perfil?volta=${encodeURIComponent(returnTo)}` : returnTo;
  return redirect(destination, { headers: { "Set-Cookie": sessionCookie(r.dados.sessao) } });
}

export default function SignIn({ actionData }: Route.ComponentProps) {
  const [search] = useSearchParams();
  const warning = WARNINGS[search.get("aviso") ?? ""];
  return (
    <>
      <PageMeta titulo="Entrar" indexar={false} />
      <AccountCard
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
          {warning && !actionData && <AccountMessage tom="aviso">{warning}</AccountMessage>}
          {actionData?.erro && <AccountMessage tom="erro">{actionData.erro}</AccountMessage>}
          <input type="hidden" name="volta" value={search.get("volta") ?? ""} />
          <EmailField valor={actionData?.email} />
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

export { ErrorBoundary } from "~/lib/rota";
