/**
 * Two-step registration on the same page: profile, e-mail and password; then the 6-digit code sent to the e-mail.
 * The account only exists after the code. If the e-mail already has an account, the response is the same (the notice
 * goes to the e-mail), so the page does not reveal who has an account. On an error, the fields come back filled in
 * (except the passwords) and the message appears next to the field the API pointed out. With Turnstile on, the first
 * step only reaches the backend after the challenge (lib/turnstile.server).
 *
 * @module ~/routes/sign-up
 * @layer presentation
 * @route /cadastro
 */
import { useEffect } from "react";
import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/sign-up";
import {
  SubmitButton,
  AcceptanceField,
  CodeField,
  EmailField,
  PasswordField,
  ProfileFields,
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
  callAccount,
  sessionCookie,
  problemError,
  requireAccounts,
  requireSameOrigin,
  readForm,
  problemMessage,
  requestOrigin,
  formProfile,
  requestUser,
  type FormError,
} from "~/lib/account.server";
import { passedTurnstile, turnstileSiteKey, TURNSTILE_ERROR } from "~/lib/turnstile.server";
import type { AccountProfile, OpenSession } from "~/types/account";

type ActionReply = { step: "details" | "code"; email: string; profile?: Partial<AccountProfile> } & Partial<FormError>;

const STEPS = ["Dados", "Confirmação"];
const FIELDS_WITH_ERROR = new Set(["email", "senha", "senha2", "nome", "nascimento", "uf", "perfil", "aceite"]);

export async function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  if (await requestUser(request)) throw redirect("/conta");
  return { turnstileKey: turnstileSiteKey() };
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const email = field(f, "email");
  if (field(f, "intencao") === "confirmar") {
    const r = await callAccount<OpenSession>("/cadastro/confirmar", {
      email,
      codigo: verificationCode(field(f, "codigo")),
      ...requestOrigin(request),
    });
    if (!r.ok) return { step: "code", email, error: problemMessage(r.problem) };
    return redirect("/conta?aviso=bem-vindo", { headers: { "Set-Cookie": sessionCookie(r.data.sessao) } });
  }
  const profile = formProfile(f);
  const giveBack = (e: FormError): ActionReply => ({
    step: "details",
    email,
    profile: { ...profile, nascimento: profile.nascimento ?? undefined },
    ...e,
  });
  const password = field(f, "senha");
  if (password !== field(f, "senha2")) return giveBack({ error: "As duas senhas não são iguais.", field: "senha2" });
  if (!(await passedTurnstile(f))) return giveBack({ error: TURNSTILE_ERROR });
  const r = await callAccount("/cadastro", {
    email,
    senha: password,
    ...profile,
    aceite: field(f, "aceite") === "sim",
    ip: requestOrigin(request).ip,
  });
  if (!r.ok) return giveBack(problemError(r.problem));
  return { step: "code", email };
}

export default function Registration({ actionData, loaderData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  const form = useErrorFocus(r, r?.step === "details" && !!r.error);
  if (r?.step === "code") return <ConfirmEmail r={r} />;
  const errors: Record<string, string> = r?.field && r.error ? { [r.field]: r.error } : {};
  const generalError = r?.error && !(r.field && FIELDS_WITH_ERROR.has(r.field)) ? r.error : null;

  return (
    <>
      <PageMeta title="Criar conta" index={false} />
      <AccountCard
        panel
        wide
        steps={{ titles: STEPS, current: 0 }}
        title="Criar conta"
        footer={
          <p>
            Já possui conta?{" "}
            <Link to="/entrar" className="link">
              Entrar
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-6" ref={form}>
          {generalError && <AccountMessage tone="error">{generalError}</AccountMessage>}
          {r?.error && !generalError && <AccountMessage tone="error">Verifique o campo indicado.</AccountMessage>}

          <section className="flex flex-col gap-4">
            <h2 className="font-semibold">Dados pessoais</h2>
            <ProfileFields values={r?.profile} errors={errors} />
          </section>

          <section className="flex flex-col gap-4 border-t border-slate-200 pt-5 dark:border-slate-700">
            <h2 className="font-semibold">Dados de acesso</h2>
            <EmailField value={r?.email} error={errors.email} />
            <div className="grid gap-4 sm:grid-cols-2">
              <PasswordField newOne error={errors.senha} />
              <PasswordField name="senha2" label="Confirmar senha" newOne error={errors.senha2} />
            </div>
          </section>

          <div className="flex flex-col gap-1 border-t border-slate-200 pt-5 dark:border-slate-700">
            <AcceptanceField error={errors.aceite} />
          </div>

          <HumanCheck siteKey={loaderData?.turnstileKey ?? null} />

          <div>
            <SubmitButton>Continuar</SubmitButton>
          </div>
        </Form>
      </AccountCard>
    </>
  );
}

interface ConfirmEmailProps {
  r: ActionReply;
}

function ConfirmEmail({ r }: ConfirmEmailProps) {
  const form = useErrorFocus(r, !!r.error);
  // A new step on the same address: the focus goes to its title.
  useEffect(() => {
    if (!r.error) focusHeading();
  }, [r]);

  return (
    <>
      <PageMeta title="Confirmação de e-mail" index={false} />
      <AccountCard
        panel
        steps={{ titles: STEPS, current: 1 }}
        title="Confirmação de e-mail"
        description={
          <div className="flex flex-col gap-3">
            <p>
              Enviamos um e-mail para <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>. Digite o código da
              mensagem mais recente.
            </p>
            {/* The site does not say whether the e-mail already has an account (it does not reveal who is registered):
                it explains what may arrive. */}
            <p>
              Se este endereço já tiver uma conta, a mensagem não traz código: traz os links para{" "}
              <Link to="/entrar" className="link">
                entrar
              </Link>{" "}
              ou{" "}
              <Link to="/recuperar-senha" className="link">
                recuperar a senha
              </Link>
              .
            </p>
          </div>
        }
        footer={
          <p>
            <Link to="/cadastro" reloadDocument className="link">
              Solicitar novo código
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-4" ref={form}>
          {r.error && (
            <AccountMessage tone="error">{r.error} Confira se é o código da mensagem mais recente: um novo pedido troca o código.</AccountMessage>
          )}
          <input type="hidden" name="intencao" value="confirmar" />
          <input type="hidden" name="email" value={r.email} />
          <CodeField />
          <div>
            <SubmitButton>Confirmar</SubmitButton>
          </div>
        </Form>
      </AccountCard>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
