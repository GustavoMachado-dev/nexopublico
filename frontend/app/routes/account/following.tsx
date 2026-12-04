/**
 * Followed items, each with its news of the last 30 days, the most recent first (there are no alert e-mails).
 * Forms work without JavaScript, like the rest of the account area.
 *
 * @module ~/routes/account/following
 * @layer presentation
 * @route /conta/seguindo
 */
import { Form, Link } from "react-router";
import type { Route } from "./+types/following";
import { SubmitButton, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/account.server";
import { data, deputyTitle, instant } from "~/lib/format";
import type { FollowedItem, Following } from "~/types/account";

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<Following>("/seguimentos", { sessao: token });
  return { following: r.ok ? r.data : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const r = await callAccount("/deixar-de-seguir", { sessao: token, tipo: field(f, "tipo"), alvo: field(f, "alvo") });
  return r.ok ? { notice: "Item removido." } : { error: problemMessage(r.problem) };
}

/** Label of the item's kind; for a deputy, the title by the sex the Chamber publishes (never a guessed gender). */
function kind(i: FollowedItem): string {
  switch (i.tipo) {
    case "DEPUTADO":
      return deputyTitle(i.sexo);
    case "PROPOSICAO":
      return "Proposição";
    case "TEMA":
      return "Tema";
    case "PLENARIO":
      return "Plenário";
  }
}

function link(i: FollowedItem): string {
  switch (i.tipo) {
    case "DEPUTADO":
      return `/deputados/${i.alvo}`;
    case "PROPOSICAO":
      return `/proposicoes/${i.alvo}`;
    case "TEMA":
      return `/proposicoes?tema=${i.alvo}`;
    case "PLENARIO":
      return "/votacoes?orgao=PLEN";
  }
}

export default function FollowingPage({ loaderData, actionData }: Route.ComponentProps) {
  const { following } = loaderData;

  return (
    <>
      <PageMeta title="Seguindo" index={false} />
      {actionData?.notice && <AccountMessage tone="warning">{actionData.notice}</AccountMessage>}
      {actionData?.error && <AccountMessage tone="error">{actionData.error}</AccountMessage>}

      {following == null ? (
        <AccountMessage tone="error">Não foi possível carregar os itens seguidos agora. Tente de novo em instantes.</AccountMessage>
      ) : (
        <>
          <Section title="Itens seguidos">
            {following.itens.length === 0 ? (
              <p className="muted text-sm">
                Nenhum item seguido. Use o botão Seguir nas páginas de{" "}
                <Link to="/deputados" className="link">
                  deputados
                </Link>
                ,{" "}
                <Link to="/proposicoes" className="link">
                  proposições
                </Link>
                , temas e{" "}
                <Link to="/votacoes" className="link">
                  votações
                </Link>
                .
              </p>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                {following.itens.map((i) => (
                  <li key={`${i.tipo}:${i.alvo}`} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="label">{kind(i)}</div>
                      {i.nome ? (
                        <Link to={link(i)} className="link font-medium">
                          {i.nome}
                        </Link>
                      ) : (
                        <span className="muted">Item indisponível</span>
                      )}
                      <div className="muted mt-0.5 text-xs tabular-nums">Desde {instant(i.desde)}</div>
                      {i.novidades.length === 0 ? (
                        <p className="muted mt-2 text-xs">Sem novidades nos últimos 30 dias.</p>
                      ) : (
                        <ul className="mt-2 space-y-1 text-xs">
                          {i.novidades.map((n) => (
                            <li key={`${n.caminho}|${n.data}|${n.texto}`}>
                              <span className="muted tabular-nums">{data(n.data)}</span>{" "}
                              <Link to={n.caminho} className="link">
                                {n.texto}
                              </Link>
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                    <Form method="post">
                      <input type="hidden" name="tipo" value={i.tipo} />
                      <input type="hidden" name="alvo" value={i.alvo} />
                      <SubmitButton danger>Deixar de seguir</SubmitButton>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
          </Section>
        </>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
