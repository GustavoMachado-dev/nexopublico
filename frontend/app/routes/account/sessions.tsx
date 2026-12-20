/**
 * Account home: active sessions (browser and last access) with sign-out per session or everywhere.
 *
 * @module ~/routes/account/sessions
 * @layer presentation
 * @route /conta
 */
import { Form, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/sessions";
import type { loader as accountLoader } from "./layout";
import { SubmitButton, TextSizeChoice, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { Section, Badge } from "~/components/ui";
import { field, readForm, callAccount, requireSameOrigin, requireUser, problemMessage } from "~/lib/account.server";
import { instant } from "~/lib/format";
import { profileTitle } from "~/lib/profile";
import type { ListedSession } from "~/types/account";

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<ListedSession[]>("/sessoes", { sessao: token });
  return { sessions: r.ok ? r.data : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const r = await callAccount("/sessoes/encerrar", { sessao: token, id: field(f, "id") });
  return r.ok ? { notice: "Dispositivo desconectado." } : { error: problemMessage(r.problem) };
}

export default function Sessions({ loaderData, actionData }: Route.ComponentProps) {
  const user = useRouteLoaderData<typeof accountLoader>("routes/account/layout")?.user;
  const [search] = useSearchParams();
  const { sessions } = loaderData;

  return (
    <>
      <PageMeta title="Minha conta" index={false} />
      {search.get("aviso") === "bem-vindo" && !actionData && <AccountMessage tone="warning">Conta criada.</AccountMessage>}
      {actionData?.notice && <AccountMessage tone="warning">{actionData.notice}</AccountMessage>}
      {actionData?.error && <AccountMessage tone="error">{actionData.error}</AccountMessage>}

      <div className="grid gap-6 xl:grid-cols-2">
        <Section title="Conta">
          <dl className="grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt className="label">E-mail</dt>
              <dd className="mt-0.5 break-all">{user?.email}</dd>
            </div>
            <div>
              <dt className="label">Criada em</dt>
              <dd className="mt-0.5 tabular-nums">{instant(user?.criadoEm)}</dd>
            </div>
            {user?.perfil && (
              <>
                <div>
                  <dt className="label">Nome</dt>
                  <dd className="mt-0.5">{user.perfil.nome}</dd>
                </div>
                <div>
                  <dt className="label">UF e perfil</dt>
                  <dd className="mt-0.5">
                    {user.perfil.uf} · {profileTitle(user.perfil.perfil)}
                  </dd>
                </div>
              </>
            )}
          </dl>
        </Section>

        <Section title="Acessibilidade">
          <TextSizeChoice />
        </Section>
      </div>

      <Section
        title="Dispositivos conectados"
        actions={
          <Form method="post" action="/sair">
            <input type="hidden" name="todas" value="sim" />
            <SubmitButton danger>Sair de todos</SubmitButton>
          </Form>
        }
      >
        {sessions == null ? (
          <AccountMessage tone="error">Não foi possível listar as sessões agora. Tente de novo em instantes.</AccountMessage>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-700">
            {sessions.map((s) => (
              <li key={s.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <div className="flex items-center gap-2 font-medium">
                    {s.descricao ?? "Navegador não identificado"}
                    {s.atual && <Badge tone="accent">Este dispositivo</Badge>}
                  </div>
                  <div className="muted mt-0.5 text-xs tabular-nums">Conectado desde {instant(s.criadaEm)}</div>
                </div>
                {s.atual ? (
                  <Form method="post" action="/sair">
                    <SubmitButton danger>Sair</SubmitButton>
                  </Form>
                ) : (
                  <Form method="post">
                    <input type="hidden" name="id" value={s.id} />
                    <SubmitButton danger label={`Desconectar ${s.descricao ?? "navegador não identificado"}, conectado desde ${instant(s.criadaEm)}`}>
                      Desconectar
                    </SubmitButton>
                  </Form>
                )}
              </li>
            ))}
          </ul>
        )}
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
