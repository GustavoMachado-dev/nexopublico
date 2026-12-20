/**
 * E-mail change and account deletion: both ask for the current password and then the 6-digit code (sent to the new
 * e-mail for a change; to the account's e-mail for deletion). Each form states which section it belongs to
 * (`intencao`).
 *
 * @module ~/routes/account/data
 * @layer presentation
 * @route /conta/dados
 */
import { Form, redirect } from "react-router";
import type { Route } from "./+types/data";
import { SubmitButton, CodeField, EmailField, PasswordField, AccountMessage, useErrorFocus, verificationCode } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { IconDownload } from "~/components/icons";
import { Section } from "~/components/ui";
import {
  field,
  readForm,
  callAccount,
  clearedSessionCookie,
  requireSameOrigin,
  requireUser,
  problemMessage,
  requestOrigin,
} from "~/lib/account.server";

type ActionReply = { section: "email" | "deletion"; step: "start" | "code" | "done"; error?: string; newEmail?: string };

export async function loader({ request }: Route.LoaderArgs) {
  await requireUser(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const { ip } = requestOrigin(request);
  const code = verificationCode(field(f, "codigo"));
  switch (field(f, "intencao")) {
    case "trocar-email": {
      const newEmail = field(f, "novoEmail");
      const r = await callAccount("/email/trocar", { sessao: token, senha: field(f, "senha"), novoEmail: newEmail, ip });
      return r.ok ? { section: "email", step: "code", newEmail } : { section: "email", step: "start", newEmail, error: problemMessage(r.problem) };
    }
    case "confirmar-email": {
      const newEmail = field(f, "novoEmail");
      const r = await callAccount("/email/trocar/confirmar", { sessao: token, codigo: code });
      return r.ok ? { section: "email", step: "done", newEmail } : { section: "email", step: "code", newEmail, error: problemMessage(r.problem) };
    }
    case "excluir": {
      const r = await callAccount("/excluir", { sessao: token, senha: field(f, "senha"), ip });
      return r.ok ? { section: "deletion", step: "code" } : { section: "deletion", step: "start", error: problemMessage(r.problem) };
    }
    case "confirmar-exclusao": {
      const r = await callAccount("/excluir/confirmar", { sessao: token, codigo: code });
      if (!r.ok) return { section: "deletion", step: "code", error: problemMessage(r.problem) };
      return redirect("/entrar?aviso=conta-excluida", { headers: { "Set-Cookie": clearedSessionCookie() } });
    }
    default:
      return { section: "email", step: "start", error: "Pedido não reconhecido." };
  }
}

export default function AccountData({ actionData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  const email = r?.section === "email" ? r : undefined;
  const deletion = r?.section === "deletion" ? r : undefined;
  const emailForm = useErrorFocus(email, !!email?.error);
  const deletionForm = useErrorFocus(deletion, !!deletion?.error);

  return (
    <>
      <PageMeta title="Dados e privacidade" index={false} />

      <div className="grid items-start gap-6 xl:grid-cols-2">
        <Section title="Alterar e-mail">
          {email?.step === "done" ? (
            <AccountMessage tone="warning">E-mail alterado para {email.newEmail}.</AccountMessage>
          ) : email?.step === "code" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4" ref={emailForm}>
              <AccountMessage tone="warning">Código de verificação enviado para {email.newEmail}.</AccountMessage>
              {email.error && <AccountMessage tone="error">{email.error}</AccountMessage>}
              <input type="hidden" name="intencao" value="confirmar-email" />
              <input type="hidden" name="novoEmail" value={email.newEmail} />
              {/* The form changed under the button just pressed: the focus goes to the field to fill in. */}
              <CodeField autoFocus={!email.error} />
              <div>
                <SubmitButton>Confirmar</SubmitButton>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4" ref={emailForm}>
              {email?.error && <AccountMessage tone="error">{email.error}</AccountMessage>}
              <input type="hidden" name="intencao" value="trocar-email" />
              <EmailField name="novoEmail" label="Novo e-mail" value={email?.newEmail} />
              <PasswordField label="Senha atual" />
              <div>
                <SubmitButton>Enviar código</SubmitButton>
              </div>
            </Form>
          )}
        </Section>

        <Section title="Exportar dados" description="Cópia dos dados da conta em formato JSON.">
          <a href="/conta/exportar" download className="btn">
            <IconDownload /> Baixar JSON
          </a>
        </Section>

        <Section title="Excluir conta" description="Exclui permanentemente a conta e os dados associados.">
          {deletion?.step === "code" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4" ref={deletionForm}>
              <AccountMessage tone="warning">Código de verificação enviado para o e-mail da conta.</AccountMessage>
              {deletion.error && <AccountMessage tone="error">{deletion.error}</AccountMessage>}
              <input type="hidden" name="intencao" value="confirmar-exclusao" />
              <CodeField autoFocus={!deletion.error} />
              <div>
                <SubmitButton danger>Excluir conta</SubmitButton>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4" ref={deletionForm}>
              {deletion?.error && <AccountMessage tone="error">{deletion.error}</AccountMessage>}
              <input type="hidden" name="intencao" value="excluir" />
              <PasswordField label="Senha atual" />
              <div>
                <SubmitButton danger>Continuar</SubmitButton>
              </div>
            </Form>
          )}
        </Section>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
