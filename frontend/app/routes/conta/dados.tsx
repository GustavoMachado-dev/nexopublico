import { Form, redirect } from "react-router";
import type { Route } from "./+types/dados";
import { SubmitButton, CodeField, EmailField, PasswordField, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { IconDownload } from "~/components/icones";
import { Section } from "~/components/ui";
import { field, readForm, callAccount, clearedSessionCookie, requireSameOrigin, requireUser, problemMessage, requestOrigin } from "~/lib/conta.server";

/*
 * E-mail change and account deletion: both ask for the current password and then the 6-digit code (sent to the new
 * e-mail for a change; to the account's e-mail for deletion). Each form states which section it belongs to
 * (`intencao`).
 */

type ActionReply = { secao: "email" | "exclusao"; etapa: "inicio" | "codigo" | "feito"; erro?: string; novoEmail?: string };

export async function loader({ request }: Route.LoaderArgs) {
  await requireUser(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const { ip } = requestOrigin(request);
  const code = field(f, "codigo").trim();
  switch (field(f, "intencao")) {
    case "trocar-email": {
      const newEmail = field(f, "novoEmail");
      const r = await callAccount("/email/trocar", { sessao: token, senha: field(f, "senha"), novoEmail: newEmail, ip });
      return r.ok ? { secao: "email", etapa: "codigo", novoEmail: newEmail } : { secao: "email", etapa: "inicio", novoEmail: newEmail, erro: problemMessage(r.problema) };
    }
    case "confirmar-email": {
      const newEmail = field(f, "novoEmail");
      const r = await callAccount("/email/trocar/confirmar", { sessao: token, codigo: code });
      return r.ok ? { secao: "email", etapa: "feito", novoEmail: newEmail } : { secao: "email", etapa: "codigo", novoEmail: newEmail, erro: problemMessage(r.problema) };
    }
    case "excluir": {
      const r = await callAccount("/excluir", { sessao: token, senha: field(f, "senha"), ip });
      return r.ok ? { secao: "exclusao", etapa: "codigo" } : { secao: "exclusao", etapa: "inicio", erro: problemMessage(r.problema) };
    }
    case "confirmar-exclusao": {
      const r = await callAccount("/excluir/confirmar", { sessao: token, codigo: code });
      if (!r.ok) return { secao: "exclusao", etapa: "codigo", erro: problemMessage(r.problema) };
      return redirect("/entrar?aviso=conta-excluida", { headers: { "Set-Cookie": clearedSessionCookie() } });
    }
    default:
      return { secao: "email", etapa: "inicio", erro: "Pedido não reconhecido." };
  }
}

export default function AccountData({ actionData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  const email = r?.secao === "email" ? r : undefined;
  const deletion = r?.secao === "exclusao" ? r : undefined;
  return (
    <>
      <PageMeta titulo="Dados e privacidade" index={false} />

      <div className="grid items-start gap-6 xl:grid-cols-2">
        <Section titulo="Alterar e-mail">
          {email?.etapa === "feito" ? (
            <AccountMessage tone="aviso">E-mail alterado para {email.novoEmail}.</AccountMessage>
          ) : email?.etapa === "codigo" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              <AccountMessage tone="aviso">Código de verificação enviado para {email.novoEmail}.</AccountMessage>
              {email.erro && <AccountMessage tone="erro">{email.erro}</AccountMessage>}
              <input type="hidden" name="intencao" value="confirmar-email" />
              <input type="hidden" name="novoEmail" value={email.novoEmail} />
              <CodeField />
              <div>
                <SubmitButton>Confirmar</SubmitButton>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              {email?.erro && <AccountMessage tone="erro">{email.erro}</AccountMessage>}
              <input type="hidden" name="intencao" value="trocar-email" />
              <EmailField name="novoEmail" label="Novo e-mail" value={email?.novoEmail} />
              <PasswordField label="Senha atual" />
              <div>
                <SubmitButton>Enviar código</SubmitButton>
              </div>
            </Form>
          )}
        </Section>

        <Section titulo="Exportar dados" descricao="Cópia dos dados da conta em formato JSON.">
          <a href="/conta/exportar" download className="botao">
            <IconDownload /> Baixar JSON
          </a>
        </Section>

        <Section
          titulo="Excluir conta"
          descricao="Exclui permanentemente a conta e os dados associados."
        >
          {deletion?.etapa === "codigo" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              <AccountMessage tone="aviso">Código de verificação enviado para o e-mail da conta.</AccountMessage>
              {deletion.erro && <AccountMessage tone="erro">{deletion.erro}</AccountMessage>}
              <input type="hidden" name="intencao" value="confirmar-exclusao" />
              <CodeField />
              <div>
                <SubmitButton danger>Excluir conta</SubmitButton>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              {deletion?.erro && <AccountMessage tone="erro">{deletion.erro}</AccountMessage>}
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

export { ErrorBoundary } from "~/lib/rota";
