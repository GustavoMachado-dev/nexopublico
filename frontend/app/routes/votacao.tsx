import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useLinkWithParameters } from "~/lib/use-parametros";
import type { Route } from "./+types/votacao";
import { Selection } from "~/components/controles";
import { DeputyLink } from "~/components/deputado";
import { IndexBar, VOTE_COLOR, voteColor, Legend, VoteMark } from "~/components/graficos";
import { HowWeCalculate, Section, ResultBadge, PageTitle } from "~/components/ui";
import { fetchVotingEvent } from "~/server/votacoes.server";
import { withCache } from "~/lib/cache-cliente";
import { data, dateTime, index, deputyName } from "~/lib/formato";
import { votingTitle } from "~/lib/votacao";
import type { IndividualVote } from "~/types/votacoes";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { previewDescription, votingPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";
import { VotingScoreboard, votingScore } from "~/components/votacao";
import { Embed } from "~/components/incorporar";
import { ReportLink } from "~/components/relatorio";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = (params.id ?? "").slice(0, 30);
  return { votacao: await fetchVotingEvent(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("votacao", args);

const VOTE_ORDER = ["Sim", "Não", "Abstenção", "Obstrução"];

export default function VotingEventPage({ loaderData }: Route.ComponentProps) {
  const { votacao: v } = loaderData;
  const preview = votingPreview(v);
  const score = votingScore(v);
  const parties = [...v.partidos].sort((a, b) => b.sim + b.nao + b.abstencao + b.obstrucao - (a.sim + a.nao + a.abstencao + a.obstrucao));
  // Pelo projeto em jogo ("PLP 128/2025"), com o tipo da votação ("Destaque de Emenda (DTQ 11/0)") ao lado.
  const name = votingTitle(v.proposicao, v.proposicoesAfetadas);
  const title = name.principal ?? `Votação ${v.id}`;
  const synopsis = (v.proposicoesAfetadas.find((p) => p.titulo === name.principal) ?? v.proposicao)?.ementa;

  return (
    <>
      <PageMeta titulo={`${title} — votação de ${data(v.data)}`} descricao={previewDescription(preview)} imagem={previewImage("votacoes", v.id, preview)} />
      <PageTitle
        sobretitulo={[v.orgao?.nome ?? "Votação", dateTime(v.registro ?? v.data), name.detalhe].filter(Boolean).join(" · ")}
        titulo={title}
        descricao={
          <div className="flex flex-col gap-3">
            {synopsis && name.detalhe && <p className="line-clamp-3">{synopsis}</p>}
            <p className="flex flex-wrap items-center gap-2">
              <ResultBadge resultado={v.resultado} />
              <span>{v.descricao}</span>
            </p>
          </div>
        }
        voltar={{ href: "/votacoes", texto: "Votações" }}
        acoes={<ReportLink recortes={[`votacao:${v.id}`]} />}
      />

      <div className="space-y-6">
        {score ? (
          <Section titulo="Placar">
            <VotingScoreboard placar={score} />
            <Embed caminho={`/incorporar/votacoes/${v.id}`} titulo={`${title} — votação de ${data(v.data)}`} altura={300} />
          </Section>
        ) : (
          <Section>
            <p className="text-sm">
              Votação <strong>simbólica</strong>: os deputados não registram voto individual, só o resultado é publicado.
            </p>
          </Section>
        )}

        {(v.proposicao || v.proposicoesAfetadas.length > 0) && (
          <Section titulo="Proposições">
            <ul className="space-y-2 text-sm">
              {v.proposicao && (
                <li>
                  <span className="suave">Votada: </span>
                  <Link to={`/proposicoes/${v.proposicao.id}`} className="link">
                    {v.proposicao.titulo}
                  </Link>
                  {v.proposicao.ementa && <p className="suave">{v.proposicao.ementa}</p>}
                </li>
              )}
              {v.proposicoesAfetadas
                .filter((p) => p.id !== v.proposicao?.id)
                .map((p) => (
                  <li key={p.id}>
                    <span className="suave">Afetada: </span>
                    <Link to={`/proposicoes/${p.id}`} className="link">
                      {p.titulo}
                    </Link>
                    {p.ementa && <p className="suave">{p.ementa}</p>}
                  </li>
                ))}
            </ul>
          </Section>
        )}

        {v.nominal && (
          <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
            <Section titulo="Orientações" descricao="O que cada bancada e o Governo recomendaram.">
              {v.orientacoes.length === 0 ? (
                <p className="suave text-sm">Sem orientações publicadas (só existem no Plenário).</p>
              ) : (
                <ul className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
                  {v.orientacoes.map((o) => (
                    <li key={o.bancada} className="flex justify-between gap-3 py-1.5">
                      <span className={/governo/i.test(o.bancada) ? "font-semibold" : ""}>{o.bancada}</span>
                      <VoteMark voto={o.orientacao} />
                    </li>
                  ))}
                </ul>
              )}
            </Section>

            <Section
              titulo="Votos por partido"
              descricao={
                <span className="inline-flex items-center gap-1">
                  Coesão: 0 = bancada dividida ao meio, 1 = todos votaram igual. <HowWeCalculate metrica="coesao" />
                </span>
              }
            >
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="suave border-b border-slate-200 text-left dark:border-slate-700">
                      <th className="py-2 pr-2 font-medium">Partido</th>
                      <th className="px-2 text-right font-medium">Sim</th>
                      <th className="px-2 text-right font-medium">Não</th>
                      <th className="hidden px-2 text-right font-medium sm:table-cell">Abst.</th>
                      <th className="hidden px-2 text-right font-medium sm:table-cell">Obstr.</th>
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
                        <td className="hidden px-2 text-right tabular-nums sm:table-cell">{p.abstencao}</td>
                        <td className="hidden px-2 text-right tabular-nums sm:table-cell">{p.obstrucao}</td>
                        <td className="px-2">
                          <VoteMark voto={p.orientacao} />
                        </td>
                        <td className="px-2">
                          <IndexBar valor={p.coesao} texto={index(p.coesao)} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Section>
          </div>
        )}

        {v.nominal && v.votos.length > 0 && <VoteGrid votos={v.votos} />}

        {v.dissidentes.length > 0 && (
          <Section titulo="Dissidentes" descricao="Votaram diferente da orientação Sim ou Não do próprio partido.">
            <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
              {v.dissidentes.map((d) => (
                <li key={d.deputado.id} className="flex items-center justify-between gap-2">
                  <DeputyLink deputado={d.deputado} />
                  <VoteMark voto={d.voto} />
                </li>
              ))}
            </ul>
          </Section>
        )}
      </div>
      <HowToCite titulo={`${title} — votação de ${data(v.data)}`} recursos={[...SOURCES.votacoes, ...SOURCES.deputados]} anos={[Number(v.data.slice(0, 4))]} />
    </>
  );
}

/**
 * Um quadrado por deputado, agrupados pelo voto ou, com ?agrupar=partido, uma linha por partido (do maior ao
 * menor) com os votos em ordem. Filtro por partido (no agrupamento por voto) e destaque por nome.
 */
function VoteGrid({ votos: votes }: { votos: IndividualVote[] }) {
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const byParty = search.get("agrupar") === "partido";
  const [party, setParty] = useState("");
  const [name, setName] = useState("");
  const parties = useMemo(() => [...new Set(votes.map((v) => v.deputado.partido ?? "Sem partido"))].sort(), [votes]);
  const searchTerm = name.trim().toLocaleLowerCase("pt-BR");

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

  const squares = (items: IndividualVote[]) => (
    <ul className="flex flex-wrap gap-1">
      {items.map((v) => {
        const depName = deputyName(v.deputado);
        const highlighted = searchTerm.length >= 2 && depName.toLocaleLowerCase("pt-BR").includes(searchTerm);
        return (
          <li key={v.deputado.id}>
            <Link
              to={`/deputados/${v.deputado.id}`}
              title={`${depName} (${v.deputado.partido ?? "sem partido"}): ${v.voto}`}
              className={`block size-4 rounded-[3px] ${voteColor(v.voto)} ${searchTerm.length >= 2 && !highlighted ? "opacity-20" : ""} ${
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

  return (
    <Section
      titulo="Como cada deputado votou"
      descricao={
        byParty
          ? "Uma linha por partido, do maior ao menor; ao lado, os votos Sim e Não. As cores indicam o voto, nunca o partido."
          : "Cada quadrado é um deputado, agrupado pelo voto (as cores indicam o voto, nunca o partido). Passe o mouse para ver o nome; clique para abrir o perfil."
      }
      acoes={
        <>
          <div className="trilho-segmentos" role="group" aria-label="Agrupar">
            <Link to={linkWith({ agrupar: null })} preventScrollReset replace className="segmento" aria-current={!byParty ? "true" : undefined}>
              Por voto
            </Link>
            <Link to={linkWith({ agrupar: "partido" })} preventScrollReset replace className="segmento" aria-current={byParty ? "true" : undefined}>
              Por partido
            </Link>
          </div>
          {!byParty && (
            <Selection
              rotulo="Filtrar por partido"
              rotuloVisivel={false}
              disposicao="linha"
              todos="Todos os partidos"
              valor={party}
              aoMudar={setParty}
              opcoes={parties.map((p) => ({ valor: p, texto: p }))}
            />
          )}
          <input
            type="search"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Destacar pelo nome"
            className="campo w-44 py-1.5"
            aria-label="Destacar deputado pelo nome"
          />
        </>
      }
    >
      {byParty ? (
        <ul className="flex flex-col gap-1.5">
          {groups.map(([acronym, items]) => (
            <li key={acronym} className="grid grid-cols-[9rem_1fr] items-start gap-3">
              <span className="flex items-baseline justify-between gap-2 text-sm">
                <span className="truncate font-medium" title={acronym}>
                  {acronym}
                </span>
                <span className="suave text-xs whitespace-nowrap tabular-nums">
                  {items.filter((v) => v.voto === "Sim").length}–{items.filter((v) => v.voto === "Não").length}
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
                {vote} <span className="suave font-normal tabular-nums">({items.length})</span>
              </div>
              {squares(items)}
            </div>
          ))}
        </div>
      )}
      <Legend
        className="mt-6"
        itens={[...VOTE_ORDER, "Outro"].map((v) => ({ cor: v === "Outro" ? "bg-voto-outro" : VOTE_COLOR[v], rotulo: v === "Outro" ? "Outros (Art. 17 etc.)" : v }))}
      />
    </Section>
  );
}

function voteIndex(vote: string) {
  const i = VOTE_ORDER.indexOf(vote);
  return i === -1 ? VOTE_ORDER.length : i;
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
