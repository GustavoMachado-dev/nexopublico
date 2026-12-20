/**
 * Followed items, each with its news of the last 30 days as a timeline grouped by day, the most recent first (there
 * are no alert e-mails). The first news show up at once and the rest stay in a <details>; forms and the disclosure
 * work without JavaScript, like the rest of the account area.
 *
 * @module ~/routes/account/following
 * @layer presentation
 * @route /conta/seguindo
 */
import { Form, Link } from "react-router";
import type { Route } from "./+types/following";
import { SubmitButton, AccountMessage } from "~/components/account";
import { VoteMark } from "~/components/charts";
import { IconChevron } from "~/components/icons";
import { PageMeta } from "~/components/sharing";
import { Badge, ResultBadge, Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/account.server";
import { data, deputyTitle, instant } from "~/lib/format";
import type { FollowedItem, FollowNews, Following } from "~/types/account";

/** News shown at once per item; the rest open in "Mostrar mais". */
const VISIBLE = 5;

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

/** Verb or noun that opens a news item (the verbs have no gender in Portuguese). */
const NEWS_LABEL: Record<FollowNews["tipo"], string> = {
  VOTO: "Votou",
  AUTORIA: "Apresentou",
  COAUTORIA: "Coassinou",
  PROPOSICAO: "Nova proposição",
  TRAMITACAO: "Tramitação",
  VOTACAO: "Votação",
};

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
        <Section
          title="Itens seguidos"
          description={
            following.itens.length === 0
              ? undefined
              : `Novidades dos últimos 30 dias. Seguindo ${following.itens.length} de ${following.maximo} itens possíveis.`
          }
        >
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
                <li key={`${i.tipo}:${i.alvo}`} className="py-5 first:pt-0 last:pb-0">
                  <FollowedEntry item={i} />
                </li>
              ))}
            </ul>
          )}
        </Section>
      )}
    </>
  );
}

interface FollowedEntryProps {
  item: FollowedItem;
}

/** One followed item: the header with the unfollow button and the timeline of its news. */
function FollowedEntry({ item: i }: FollowedEntryProps) {
  const count = i.novidades.length;
  const first = i.novidades.slice(0, VISIBLE);
  const rest = i.novidades.slice(VISIBLE);

  return (
    <article aria-labelledby={`seguido-${i.tipo}-${i.alvo}`}>
      <header className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          <div className="label">{kind(i)}</div>
          <h3 id={`seguido-${i.tipo}-${i.alvo}`} className="mt-0.5 text-base font-semibold">
            {i.nome ? (
              <Link to={link(i)} className="link">
                {i.nome}
              </Link>
            ) : (
              <span className="muted">Item indisponível</span>
            )}
          </h3>
          <p className="muted mt-0.5 text-xs tabular-nums">
            Seguindo desde {instant(i.desde).slice(0, 10)} · {count === 0 ? "sem novidades" : count === 1 ? "1 novidade" : `${count} novidades`} nos
            últimos 30 dias
          </p>
        </div>
        <Form method="post" className="shrink-0">
          <input type="hidden" name="tipo" value={i.tipo} />
          <input type="hidden" name="alvo" value={i.alvo} />
          <SubmitButton danger label={`Deixar de seguir ${i.nome ?? kind(i)}`}>
            Deixar de seguir
          </SubmitButton>
        </Form>
      </header>

      {count > 0 && (
        <div className="mt-4">
          <Timeline news={first} />
          {rest.length > 0 && (
            <details className="group mt-1">
              <summary className="link inline-flex cursor-pointer list-none items-center gap-1 text-sm [&::-webkit-details-marker]:hidden">
                <IconChevron className="size-4 transition-transform motion-reduce:transition-none group-open:rotate-180" />
                <span className="group-open:hidden">
                  Mostrar mais {rest.length} {rest.length === 1 ? "novidade" : "novidades"}
                </span>
                <span className="hidden group-open:inline">Mostrar menos</span>
              </summary>
              <div className="mt-3">
                <Timeline news={rest} />
              </div>
            </details>
          )}
        </div>
      )}
    </article>
  );
}

interface TimelineProps {
  news: FollowNews[];
}

/** News grouped by day (they come sorted, most recent first), on a vertical line. */
function Timeline({ news }: TimelineProps) {
  const byDay: [string, FollowNews[]][] = [];
  for (const n of news) {
    const last = byDay.at(-1);
    if (last && last[0] === n.data) last[1].push(n);
    else byDay.push([n.data, [n]]);
  }

  return (
    <ol className="ml-1 border-l border-slate-200 dark:border-slate-700">
      {byDay.map(([day, items]) => (
        <li key={day} className="relative pb-4 pl-5 last:pb-1">
          <span className="absolute top-1.5 -left-[5px] size-2.5 rounded-full bg-slate-300 dark:bg-slate-600" aria-hidden="true" />
          <time dateTime={day} className="muted text-xs font-medium tabular-nums">
            {data(day)}
          </time>
          <ul className="mt-1 space-y-1">
            {items.map((n) => (
              <li key={`${n.caminho}|${n.tipo}|${n.titulo}|${n.texto}`}>
                <NewsLine news={n} />
              </li>
            ))}
          </ul>
        </li>
      ))}
    </ol>
  );
}

interface NewsLineProps {
  news: FollowNews;
}

/**
 * One news item as a link to its page: what happened (label, vote, proposal, outcome, body) on the first line and the
 * summary, in at most two lines, below. A news item without a known kind falls back to its sentence.
 */
function NewsLine({ news: n }: NewsLineProps) {
  const label = NEWS_LABEL[n.tipo];

  return (
    <Link
      to={n.caminho}
      className="group -mx-2 block rounded-lg px-2 py-1.5 hover:bg-slate-100 focus-visible:bg-slate-100 dark:hover:bg-slate-800/60 dark:focus-visible:bg-slate-800/60"
    >
      {label ? (
        <>
          <span className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm">
            <span className="muted">{label}</span>
            {n.tipo === "VOTO" && n.voto && (
              <span className="font-medium">
                <VoteMark vote={n.voto} />
              </span>
            )}
            {n.titulo && <span className="font-semibold text-accent-700 group-hover:underline dark:text-accent-300">{n.titulo}</span>}
            <ResultBadge result={n.resultado} />
            {n.orgao && <Badge>{n.orgao}</Badge>}
          </span>
          {n.resumo && <span className="mt-0.5 line-clamp-2 block text-sm text-slate-700 dark:text-slate-300">{n.resumo}</span>}
        </>
      ) : (
        <span className="text-sm">{n.texto}</span>
      )}
    </Link>
  );
}

export { ErrorBoundary } from "~/lib/route";
