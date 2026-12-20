/**
 * Voting event page: result, scoreboard, party guidance and the vote of each deputy.
 *
 * @module ~/routes/voting-event
 * @layer presentation
 * @route /votacoes/:id
 */
import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useLinkWithParameters } from "~/lib/use-parameters";
import type { Route } from "./+types/voting-event";
import { SingleSelect } from "~/components/controls";
import { DeputyLink } from "~/components/deputy";
import { IndexBar, VOTE_COLOR, VOTE_PATTERN, voteColor, Legend, VoteMark } from "~/components/charts";
import { HowWeCalculate, Section, ResultBadge, PageTitle } from "~/components/ui";
import { fetchVotingEvent } from "~/server/voting.server";
import { withCache } from "~/lib/client-cache";
import { data, dateTime, index, deputyName } from "~/lib/format";
import { votingTitle } from "~/lib/voting";
import type { IndividualVote } from "~/types/voting";
import { previewImage, PageMeta } from "~/components/sharing";
import { previewDescription, votingPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";
import { VotingScoreboard, votingScore } from "~/components/voting";
import { Embed } from "~/components/embed";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = (params.id ?? "").slice(0, 30);
  return { votingEvent: await fetchVotingEvent(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("votacao", args);

const VOTE_ORDER = ["Sim", "Não", "Abstenção", "Obstrução"];

export default function VotingEventPage({ loaderData }: Route.ComponentProps) {
  const { votingEvent: v } = loaderData;
  const preview = votingPreview(v);
  const score = votingScore(v);
  const parties = [...v.partidos].sort((a, b) => b.sim + b.nao + b.abstencao + b.obstrucao - (a.sim + a.nao + a.abstencao + a.obstrucao));
  // By the bill at stake ("PLP 128/2025"), with the voting event type ("Destaque de Emenda (DTQ 11/0)") beside it.
  const name = votingTitle(v.proposicao, v.proposicoesAfetadas);
  const title = name.principal ?? `Votação ${v.id}`;
  const synopsis = (v.proposicoesAfetadas.find((p) => p.titulo === name.principal) ?? v.proposicao)?.ementa;

  return (
    <>
      <PageMeta
        title={`${title} — votação de ${data(v.data)}`}
        description={previewDescription(preview)}
        image={previewImage("votacoes", v.id, preview)}
      />
      <PageTitle
        overline={[v.orgao?.nome ?? "Votação", dateTime(v.registro ?? v.data), name.detail].filter(Boolean).join(" · ")}
        title={title}
        description={
          <div className="flex flex-col gap-3">
            {synopsis && name.detail && <p className="line-clamp-3">{synopsis}</p>}
            <p className="flex flex-wrap items-center gap-2">
              <ResultBadge result={v.resultado} />
              <span>{v.descricao}</span>
            </p>
          </div>
        }
        goBack={{ href: "/votacoes", text: "Votações" }}
      />

      <div className="space-y-6">
        {score ? (
          <Section title="Placar">
            <VotingScoreboard score={score} />
            <Embed path={`/incorporar/votacoes/${v.id}`} title={`${title} — votação de ${data(v.data)}`} height={300} />
          </Section>
        ) : (
          <Section>
            <p className="text-sm">
              Votação <strong>simbólica</strong>: os deputados não registram voto individual, só o resultado é publicado.
            </p>
          </Section>
        )}

        {(v.proposicao || v.proposicoesAfetadas.length > 0) && (
          <Section title="Proposições">
            <ul className="space-y-2 text-sm">
              {v.proposicao && (
                <li>
                  <span className="muted">Votada: </span>
                  <Link to={`/proposicoes/${v.proposicao.id}`} className="link">
                    {v.proposicao.titulo}
                  </Link>
                  {v.proposicao.ementa && <p className="muted">{v.proposicao.ementa}</p>}
                </li>
              )}
              {v.proposicoesAfetadas
                .filter((p) => p.id !== v.proposicao?.id)
                .map((p) => (
                  <li key={p.id}>
                    <span className="muted">Afetada: </span>
                    <Link to={`/proposicoes/${p.id}`} className="link">
                      {p.titulo}
                    </Link>
                    {p.ementa && <p className="muted">{p.ementa}</p>}
                  </li>
                ))}
            </ul>
          </Section>
        )}

        {v.nominal && (
          <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
            <Section title="Orientações" description="O que cada bancada e o Governo recomendaram.">
              {v.orientacoes.length === 0 ? (
                <p className="muted text-sm">Sem orientações publicadas (só existem no Plenário).</p>
              ) : (
                <ul className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
                  {v.orientacoes.map((o) => (
                    <li key={o.bancada} className="flex justify-between gap-3 py-1.5">
                      <span className={/governo/i.test(o.bancada) ? "font-semibold" : ""}>{o.bancada}</span>
                      <VoteMark vote={o.orientacao} />
                    </li>
                  ))}
                </ul>
              )}
            </Section>

            <Section
              title="Votos por partido"
              description={
                <span className="inline-flex items-center gap-1">
                  Coesão: 0 = bancada dividida ao meio, 1 = todos votaram igual. <HowWeCalculate metric="coesao" />
                </span>
              }
            >
              <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Votos por partido">
                <table className="w-full text-sm">
                  <caption className="sr-only">Votos por partido</caption>
                  <thead>
                    <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
                      <th className="py-2 pr-2 font-medium">Partido</th>
                      <th className="px-2 text-right font-medium">Sim</th>
                      <th className="px-2 text-right font-medium">Não</th>
                      <th className="px-2 text-right font-medium">
                        <abbr title="Abstenção">Abst.</abbr>
                      </th>
                      <th className="px-2 text-right font-medium">
                        <abbr title="Obstrução">Obstr.</abbr>
                      </th>
                      <th className="px-2 font-medium">Orientou</th>
                      <th className="px-2 text-right font-medium">Coesão</th>
                    </tr>
                  </thead>
                  <tbody>
                    {parties.map((p) => (
                      <tr key={p.partido} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                        <td className="py-1.5 pr-2 font-medium">{p.partido}</td>
                        <td className="px-2 text-right tabular-nums">{p.sim}</td>
                        <td className="px-2 text-right tabular-nums">{p.nao}</td>
                        <td className="px-2 text-right tabular-nums">{p.abstencao}</td>
                        <td className="px-2 text-right tabular-nums">{p.obstrucao}</td>
                        <td className="px-2">
                          <VoteMark vote={p.orientacao} />
                        </td>
                        <td className="px-2">
                          <IndexBar value={p.coesao} text={index(p.coesao)} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Section>
          </div>
        )}

        {v.nominal && v.votos.length > 0 && <VoteGrid votes={v.votos} />}

        {v.dissidentes.length > 0 && (
          <Section title="Dissidentes" description="Votaram diferente da orientação Sim ou Não do próprio partido.">
            <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
              {v.dissidentes.map((d) => (
                <li key={d.deputado.id} className="flex items-center justify-between gap-2">
                  <DeputyLink deputy={d.deputado} />
                  <VoteMark vote={d.voto} />
                </li>
              ))}
            </ul>
          </Section>
        )}
      </div>
      <HowToCite
        title={`${title} — votação de ${data(v.data)}`}
        resources={[...SOURCES.votacoes, ...SOURCES.deputados]}
        years={[Number(v.data.slice(0, 4))]}
      />
    </>
  );
}

interface VoteGridProps {
  votes: IndividualVote[];
}

type Grouping = "voto" | "partido" | "lista";

/** Short names of the votes in the per-party counts, with the full name in the abbr title. */
const VOTE_ABBREVIATION: Record<string, string> = { Abstenção: "Abst.", Obstrução: "Obstr." };

/** Count of each vote (Sim, Não, Abstenção, Obstrução and the others together), in tally order, without zeros. */
function tally(items: readonly IndividualVote[]) {
  return [...VOTE_ORDER, "Outros"]
    .map((vote) => ({ vote, n: items.filter((v) => (vote === "Outros" ? voteIndex(v.voto) === VOTE_ORDER.length : v.voto === vote)).length }))
    .filter((c) => c.n > 0);
}

/**
 * One square per deputy, grouped by vote or, with ?agrupar=partido, one row per party (largest to smallest) with the
 * votes in order and the count of each vote; ?agrupar=lista shows the same data as a table (name, party, vote). Filter
 * by party (when grouping by vote or in the list) and highlight by name (in the list, filter by name).
 */
function VoteGrid({ votes }: VoteGridProps) {
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const param = search.get("agrupar");
  const grouping: Grouping = param === "partido" || param === "lista" ? param : "voto";
  const byParty = grouping === "partido";
  const [party, setParty] = useState("");
  const [name, setName] = useState("");
  const parties = useMemo(() => [...new Set(votes.map((v) => v.deputado.partido ?? "Sem partido"))].sort(), [votes]);
  const searchTerm = name.trim().toLocaleLowerCase("pt-BR");
  const matches = (v: IndividualVote) => deputyName(v.deputado).toLocaleLowerCase("pt-BR").includes(searchTerm);

  const groups = useMemo(() => {
    const map = new Map<string, IndividualVote[]>();
    for (const v of votes) {
      const acronym = v.deputado.partido ?? "Sem partido";
      if (!byParty && party && acronym !== party) continue;
      const key = byParty ? acronym : v.voto;
      const items = map.get(key) ?? [];
      items.push(v);
      map.set(key, items);
    }
    const arrivals = [...map.entries()];
    if (!byParty) return arrivals.sort((a, b) => voteIndex(a[0]) - voteIndex(b[0]));
    for (const [, items] of arrivals) items.sort((a, b) => voteIndex(a.voto) - voteIndex(b.voto));
    return arrivals.sort((a, b) => b[1].length - a[1].length || a[0].localeCompare(b[0]));
  }, [votes, party, byParty]);

  const rows = useMemo(
    () =>
      grouping === "lista"
        ? votes
            .filter((v) => !party || (v.deputado.partido ?? "Sem partido") === party)
            .sort((a, b) => deputyName(a.deputado).localeCompare(deputyName(b.deputado), "pt-BR"))
        : [],
    [votes, party, grouping],
  );
  const listed = searchTerm.length >= 2 ? rows.filter(matches) : rows;

  // 20 px squares 4 px apart: each target keeps a 24 px circle free of its neighbors (WCAG 2.5.8).
  const squares = (items: IndividualVote[]) => (
    <ul className="flex flex-wrap gap-1">
      {items.map((v) => {
        const depName = deputyName(v.deputado);
        const highlighted = searchTerm.length >= 2 && matches(v);
        return (
          <li key={v.deputado.id}>
            <Link
              to={`/deputados/${v.deputado.id}`}
              title={`${depName} (${v.deputado.partido ?? "sem partido"}): ${v.voto}`}
              className={`block size-5 rounded-sm ${voteColor(v.voto)} ${VOTE_PATTERN[v.voto] ?? ""} ${searchTerm.length >= 2 && !highlighted ? "opacity-20" : ""} ${
                highlighted ? "ring-2 ring-slate-900 ring-offset-1 dark:ring-white dark:ring-offset-slate-900" : "hover:ring-2 hover:ring-slate-400"
              }`}
            >
              <span className="sr-only">
                {depName}, {v.deputado.partido}: {v.voto}
              </span>
            </Link>
          </li>
        );
      })}
    </ul>
  );

  const groupingLink = (value: Grouping, text: string) => (
    <Link
      to={linkWith({ agrupar: value === "voto" ? null : value })}
      preventScrollReset
      replace
      className="segment"
      aria-current={grouping === value ? "true" : undefined}
    >
      {text}
    </Link>
  );

  return (
    <Section
      title="Como cada deputado votou"
      description={
        grouping === "lista"
          ? "Um deputado por linha, em ordem alfabética, com o partido e o voto."
          : byParty
            ? "Uma linha por partido, do maior ao menor, com a contagem de cada voto. As cores indicam o voto, nunca o partido."
            : "Cada quadrado é um deputado, agrupado pelo voto (as cores indicam o voto, nunca o partido). Passe o mouse para ver o nome; clique para abrir o perfil."
      }
      actions={
        <>
          <div className="segment-track" role="group" aria-label="Agrupar">
            {groupingLink("voto", "Por voto")}
            {groupingLink("partido", "Por partido")}
            {groupingLink("lista", "Lista")}
          </div>
          {!byParty && (
            <SingleSelect
              label="Filtrar por partido"
              visibleLabel={false}
              arrangement="row"
              all="Todos os partidos"
              value={party}
              onValueChange={setParty}
              options={parties.map((p) => ({ value: p, text: p }))}
            />
          )}
          <input
            type="search"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={grouping === "lista" ? "Filtrar pelo nome" : "Destacar pelo nome"}
            className="field w-44 py-1.5"
            aria-label={grouping === "lista" ? "Filtrar deputados pelo nome" : "Destacar deputado pelo nome"}
          />
        </>
      }
    >
      {grouping === "lista" ? (
        listed.length === 0 ? (
          <p className="muted text-sm">Nenhum deputado com esse nome.</p>
        ) : (
          <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Votos dos deputados">
            <table className="w-full text-sm">
              <caption className="sr-only">Votos dos deputados</caption>
              <thead>
                <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
                  <th scope="col" className="py-2 pr-2 font-medium">
                    Deputado
                  </th>
                  <th scope="col" className="px-2 font-medium">
                    Partido
                  </th>
                  <th scope="col" className="px-2 font-medium">
                    Voto
                  </th>
                </tr>
              </thead>
              <tbody>
                {listed.map((v) => (
                  <tr key={v.deputado.id} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                    <td className="py-1.5 pr-2">
                      <DeputyLink deputy={v.deputado} showParty={false} />
                    </td>
                    <td className="px-2">{v.deputado.partido ?? "Sem partido"}</td>
                    <td className="px-2">
                      <VoteMark vote={v.voto} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      ) : byParty ? (
        <ul className="flex flex-col gap-3 sm:gap-1.5">
          {groups.map(([acronym, items]) => (
            <li key={acronym} className="grid items-start gap-x-3 gap-y-1 sm:grid-cols-[11rem_1fr]">
              <span className="flex flex-wrap items-baseline gap-x-2 text-sm">
                <span className="font-medium">{acronym}</span>
                <span className="muted text-xs tabular-nums">
                  {tally(items).map((c, i) => (
                    <span key={c.vote} className="whitespace-nowrap">
                      {i > 0 && " · "}
                      {c.n} {VOTE_ABBREVIATION[c.vote] ? <abbr title={c.vote}>{VOTE_ABBREVIATION[c.vote]}</abbr> : c.vote}
                    </span>
                  ))}
                </span>
              </span>
              {squares(items)}
            </li>
          ))}
        </ul>
      ) : (
        <div className="space-y-4">
          {groups.map(([vote, items]) => (
            <div key={vote}>
              <div className="mb-1.5 text-sm font-medium">
                {vote} <span className="muted font-normal tabular-nums">({items.length})</span>
              </div>
              {squares(items)}
            </div>
          ))}
        </div>
      )}
      {grouping !== "lista" && (
        <Legend
          className="mt-6"
          items={[...VOTE_ORDER, "Outro"].map((v) => ({
            color: v === "Outro" ? "bg-vote-other" : `${VOTE_COLOR[v]} ${VOTE_PATTERN[v] ?? ""}`,
            label: v === "Outro" ? "Outros (Art. 17 etc.)" : v,
          }))}
        />
      )}
    </Section>
  );
}

function voteIndex(vote: string) {
  const i = VOTE_ORDER.indexOf(vote);
  return i === -1 ? VOTE_ORDER.length : i;
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
