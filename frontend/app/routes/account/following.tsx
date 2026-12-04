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
import { instant } from "~/lib/format";
import type { AlertFrequency, FollowedItem, Following } from "~/types/account";

/* Followed items and the alert e-mail frequency. Forms work without JavaScript, like the rest of the account area. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<Following>("/seguimentos", { sessao: token });
  return { following: r.ok ? r.data : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  if (field(f, "intencao") === "frequencia") {
    const r = await callAccount("/frequencia", { sessao: token, frequencia: field(f, "frequencia") });
    return r.ok ? { notice: "Preferência salva." } : { error: problemMessage(r.problem) };
  }
  const r = await callAccount("/deixar-de-seguir", { sessao: token, tipo: field(f, "tipo"), alvo: field(f, "alvo") });
  return r.ok ? { notice: "Item removido." } : { error: problemMessage(r.problem) };
}

const FREQUENCIES: { value: AlertFrequency; title: string; description: string }[] = [
  { value: "DIARIA", title: "Diário", description: "Um e-mail por dia, quando houver novidade." },
  { value: "SEMANAL", title: "Semanal", description: "Um resumo às segundas-feiras." },
  { value: "NENHUMA", title: "Sem e-mails", description: "Os itens continuam salvos nesta página." },
];

const KINDS: Record<FollowedItem["tipo"], string> = { DEPUTADO: "Deputado", PROPOSICAO: "Proposição", TEMA: "Tema", PLENARIO: "Plenário" };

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
  const { following: following } = loaderData;
  return (
    <>
      <PageMeta title="Seguindo" index={false} />
      {actionData?.notice && <AccountMessage tone="warning">{actionData.notice}</AccountMessage>}
      {actionData?.error && <AccountMessage tone="error">{actionData.error}</AccountMessage>}

      {following == null ? (
        <AccountMessage tone="error">Não foi possível carregar os itens seguidos agora. Tente de novo em instantes.</AccountMessage>
      ) : (
        <>
          <Section title="E-mails de novidades">
            <Form method="post" className="flex flex-col gap-4">
              <input type="hidden" name="intencao" value="frequencia" />
              <fieldset className="grid gap-2 sm:grid-cols-3">
                <legend className="sr-only">Frequência</legend>
                {FREQUENCIES.map((f) => (
                  <label key={f.value} className="card flex cursor-pointer items-start gap-2.5 p-3 text-sm has-[:checked]:border-accent-400">
                    <input type="radio" name="frequencia" value={f.value} defaultChecked={following.frequencia === f.value} className="mt-0.5 accent-accent-700" />
                    <span>
                      <span className="font-medium">{f.title}</span>
                      <span className="muted block text-xs">{f.description}</span>
                    </span>
                  </label>
                ))}
              </fieldset>
              <div>
                <SubmitButton>Salvar</SubmitButton>
              </div>
            </Form>
          </Section>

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
                      <div className="label">{KINDS[i.tipo]}</div>
                      {i.nome ? (
                        <Link to={link(i)} className="link font-medium">
                          {i.nome}
                        </Link>
                      ) : (
                        <span className="muted">Item indisponível</span>
                      )}
                      <div className="muted mt-0.5 text-xs tabular-nums">Desde {instant(i.desde)}</div>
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
