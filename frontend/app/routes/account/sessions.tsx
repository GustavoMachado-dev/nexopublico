import { Form, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/sessions";
import type { loader as contaLoader } from "./layout";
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
  return { sessoes: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const r = await callAccount("/sessoes/encerrar", { sessao: token, id: field(f, "id") });
  return r.ok ? { aviso: "Dispositivo desconectado." } : { erro: problemMessage(r.problema) };
}

export default function Sessions({ loaderData, actionData }: Route.ComponentProps) {
  const user = useRouteLoaderData<typeof contaLoader>("routes/account/layout")?.usuario;
  const [search] = useSearchParams();
  const { sessoes: sessions } = loaderData;
  return (
    <>
      <PageMeta titulo="Minha conta" index={false} />
      {search.get("aviso") === "bem-vindo" && !actionData && <AccountMessage tone="aviso">Conta criada.</AccountMessage>}
      {actionData?.aviso && <AccountMessage tone="aviso">{actionData.aviso}</AccountMessage>}
      {actionData?.erro && <AccountMessage tone="erro">{actionData.erro}</AccountMessage>}

      <div className="grid gap-6 xl:grid-cols-2">
        <Section titulo="Conta">
          <dl className="grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt className="rotulo">E-mail</dt>
              <dd className="mt-0.5 break-all">{user?.email}</dd>
            </div>
            <div>
              <dt className="rotulo">Criada em</dt>
              <dd className="mt-0.5 tabular-nums">{instant(user?.criadoEm)}</dd>
            </div>
            {user?.perfil && (
              <>
                <div>
                  <dt className="rotulo">Nome</dt>
                  <dd className="mt-0.5">{user.perfil.nome}</dd>
                </div>
                <div>
                  <dt className="rotulo">UF e perfil</dt>
                  <dd className="mt-0.5">
                    {user.perfil.uf} · {profileTitle(user.perfil.perfil)}
                  </dd>
                </div>
              </>
            )}
          </dl>
        </Section>

        <Section titulo="Acessibilidade">
          <TextSizeChoice />
        </Section>
      </div>

      <Section
        titulo="Dispositivos conectados"
        actions={
          <Form method="post" action="/sair">
            <input type="hidden" name="todas" value="sim" />
            <SubmitButton danger>Sair de todos</SubmitButton>
          </Form>
        }
      >
        {sessions == null ? (
          <AccountMessage tone="erro">Não foi possível listar as sessões agora. Tente de novo em instantes.</AccountMessage>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-700">
            {sessions.map((s) => (
              <li key={s.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <div className="flex items-center gap-2 font-medium">
                    {s.descricao ?? "Navegador não identificado"}
                    {s.atual && <Badge tone="destaque">Este dispositivo</Badge>}
                  </div>
                  <div className="suave mt-0.5 text-xs tabular-nums">
                    Conectado desde {instant(s.criadaEm)}
                  </div>
                </div>
                {s.atual ? (
                  <Form method="post" action="/sair">
                    <SubmitButton danger>Sair</SubmitButton>
                  </Form>
                ) : (
                  <Form method="post">
                    <input type="hidden" name="id" value={s.id} />
                    <SubmitButton danger>Desconectar</SubmitButton>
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
