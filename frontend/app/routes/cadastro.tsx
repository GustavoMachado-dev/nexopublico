import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/cadastro";
import { SubmitButton, AcceptanceField, CodeField, EmailField, PasswordField, ProfileFields, AccountCard, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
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
} from "~/lib/conta.server";
import type { AccountProfile, OpenSession } from "~/types/conta";

/*
 * Cadastro em duas etapas na mesma página: perfil, e-mail e senha; depois o código de 6 dígitos enviado ao e-mail.
 * A conta só existe depois do código. Se o e-mail já tem conta, a resposta é a mesma (o aviso vai para o e-mail),
 * para a página não revelar quem tem conta. Num erro, os campos voltam preenchidos (menos as senhas) e a mensagem
 * aparece junto do campo que a API apontou.
 */

type ActionReply = { etapa: "dados" | "codigo"; email: string; perfil?: Partial<AccountProfile> } & Partial<FormError>;

const STEPS = ["Dados", "Confirmação"];
const FIELDS_WITH_ERROR = new Set(["email", "senha", "senha2", "nome", "nascimento", "uf", "perfil", "aceite"]);

export async function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  if (await requestUser(request)) throw redirect("/conta");
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireAccounts();
  requireSameOrigin(request);
  const f = await readForm(request);
  const email = field(f, "email");
  if (field(f, "intencao") === "confirmar") {
    const r = await callAccount<OpenSession>("/cadastro/confirmar", { email, codigo: field(f, "codigo").trim(), ...requestOrigin(request) });
    if (!r.ok) return { etapa: "codigo", email, erro: problemMessage(r.problema) };
    return redirect("/conta?aviso=bem-vindo", { headers: { "Set-Cookie": sessionCookie(r.dados.sessao) } });
  }
  const profile = formProfile(f);
  const giveBack = (e: FormError): ActionReply => ({ etapa: "dados", email, perfil: { ...profile, nascimento: profile.nascimento ?? undefined }, ...e });
  const password = field(f, "senha");
  if (password !== field(f, "senha2")) return giveBack({ erro: "As duas senhas não são iguais.", campo: "senha2" });
  const r = await callAccount("/cadastro", { email, senha: password, ...profile, aceite: field(f, "aceite") === "sim", ip: requestOrigin(request).ip });
  if (!r.ok) return giveBack(problemError(r.problema));
  return { etapa: "codigo", email };
}

export default function Registration({ actionData }: Route.ComponentProps) {
  const r = actionData as ActionReply | undefined;
  if (r?.etapa === "codigo") return <ConfirmEmail r={r} />;
  const errors: Record<string, string> = r?.campo && r.erro ? { [r.campo]: r.erro } : {};
  const generalError = r?.erro && !(r.campo && FIELDS_WITH_ERROR.has(r.campo)) ? r.erro : null;
  return (
    <>
      <PageMeta titulo="Criar conta" indexar={false} />
      <AccountCard
        painel
        largo
        etapas={{ titulos: STEPS, atual: 0 }}
        titulo="Criar conta"
        rodape={
          <p>
            Já possui conta?{" "}
            <Link to="/entrar" className="link">
              Entrar
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-6">
          {generalError && <AccountMessage tom="erro">{generalError}</AccountMessage>}
          {r?.erro && !generalError && <AccountMessage tom="erro">Verifique o campo indicado.</AccountMessage>}

          <section className="flex flex-col gap-4">
            <h2 className="font-semibold">Dados pessoais</h2>
            <ProfileFields valores={r?.perfil} erros={errors} />
          </section>

          <section className="flex flex-col gap-4 border-t border-slate-200 pt-5 dark:border-slate-700">
            <h2 className="font-semibold">Dados de acesso</h2>
            <EmailField valor={r?.email} erro={errors.email} />
            <div className="grid gap-4 sm:grid-cols-2">
              <PasswordField nova erro={errors.senha} />
              <PasswordField nome="senha2" rotulo="Confirmar senha" nova erro={errors.senha2} />
            </div>
          </section>

          <div className="flex flex-col gap-1 border-t border-slate-200 pt-5 dark:border-slate-700">
            <AcceptanceField erro={errors.aceite} />
          </div>

          <div>
            <SubmitButton>Continuar</SubmitButton>
          </div>
        </Form>
      </AccountCard>
    </>
  );
}

function ConfirmEmail({ r }: { r: ActionReply }) {
  return (
    <>
      <PageMeta titulo="Confirmação de e-mail" indexar={false} />
      <AccountCard
        painel
        etapas={{ titulos: STEPS, atual: 1 }}
        titulo="Confirmação de e-mail"
        descricao={
          <div className="flex flex-col gap-3">
            <p>
              Enviamos um e-mail para <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>. Digite o código
              da mensagem mais recente.
            </p>
            {/* O site não diz se o e-mail já tem conta (não revela quem está cadastrado): explica o que pode chegar. */}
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
        rodape={
          <p>
            <Link to="/cadastro" reloadDocument className="link">
              Solicitar novo código
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-4">
          {r.erro && (
            <AccountMessage tom="erro">
              {r.erro} Confira se é o código da mensagem mais recente: um novo pedido troca o código.
            </AccountMessage>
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

export { ErrorBoundary } from "~/lib/rota";
