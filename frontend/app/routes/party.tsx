/**
 * Party page: caucus, metrics, members and migrations between parties.
 *
 * @module ~/routes/party
 * @layer presentation
 * @route /partidos/:id
 */
import { useState } from "react";
import type { Route } from "./+types/party";
import { DeputyLink } from "~/components/deputy";
import { SeriesLine } from "~/components/charts";
import { MetricCard, Section, Badge, PageTitle, IndicatorValue, indicatorBase } from "~/components/ui";
import { fetchParty } from "~/server/parties.server";
import { withCache } from "~/lib/client-cache";
import { data, index, monthYear, compactCurrency, number } from "~/lib/format";
import type { Migration } from "~/types/parties";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/sharing";
import { previewDescription, partyPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { ReportLink } from "~/components/report";
import { termYears, SOURCES } from "~/lib/citation";
import { useReferences } from "~/lib/use-references";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const term = new URL(request.url).searchParams.get("legislatura");
  return { detail: await fetchParty(request, id, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("partido", args);

export default function PartyPage({ loaderData }: Route.ComponentProps) {
  const { detail: d } = loaderData;
  const { legislaturas: terms } = useReferences();
  const p = d.partido;
  const [showAll, setShowAll] = useState(false);
  const inOffice = d.membros.filter((m) => m.situacao === "Exercício");
  const others = d.membros.filter((m) => m.situacao !== "Exercício");
  const period = `${d.legislatura}ª legislatura`;
  const preview = partyPreview(d);

  return (
    <>
      <PageMeta
        title={`${p.sigla} — ${p.nome}`}
        description={previewDescription(preview)}
        image={previewImage("partidos", p.id, preview, { legislatura: d.legislatura })}
      />
      <PageTitle
        overline={`Partido${d.numeroEleitoral ? ` · número ${d.numeroEleitoral}` : ""} · ${period}`}
        title={`${p.sigla} — ${p.nome}`}
        goBack={{ href: "/partidos", text: "Partidos" }}
        actions={<ReportLink slices={[`partido:${p.id}`]} />}
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <MetricCard label="Bancada" value={number(p.bancada)} detail="deputados em exercício" />
          <MetricCard label="Coesão média" value={index(p.coesaoMedia)} detail="0 = dividida, 1 = unânime" metric="coesao" period={period} />
          <MetricCard
            label="Alinhamento com o governo"
            value={<IndicatorValue indicator={p.alinhamentoGoverno} />}
            detail={indicatorBase(p.alinhamentoGoverno) && `${indicatorBase(p.alinhamentoGoverno)} orientações`}
            metric="alinhamentoGoverno"
            period={period}
          />
          <MetricCard
            label="Gasto médio por deputado"
            value={compactCurrency(p.gastoMedioPorDeputado)}
            detail={`total do partido: ${compactCurrency(p.gastoTotal)}`}
            metric="gasto"
            period={period}
          />
        </div>

        {d.bancadaNoTempo.length > 1 && (
          <Section title="Bancada ao longo do tempo" description="Deputados em exercício no primeiro dia de cada mês.">
            <SeriesLine
              points={d.bancadaNoTempo.map((b) => ({ x: b.mes, y: b.deputados }))}
              format={(v) => number(Math.round(v))}
              xLabel={monthYear}
            />
          </Section>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          <MigrationList title="Entradas" description="Deputados que vieram de outro partido." items={d.entradas} prefix="veio do" />
          <MigrationList title="Saídas" description="Deputados que foram para outro partido." items={d.saidas} prefix="foi para o" />
        </div>

        <Section title={`Membros (${number(d.membros.length)})`} description="Deputados com mandato pelo partido na legislatura.">
          <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {inOffice.map((m) => (
              <li key={m.deputado.id}>
                <DeputyLink deputy={m.deputado} showParty={false} />
                <span className="muted ml-1 text-xs">{m.deputado.uf}</span>
              </li>
            ))}
          </ul>
          {others.length > 0 && (
            <div className="mt-4 border-t border-slate-200 pt-3 dark:border-slate-700">
              <button type="button" className="link text-sm" aria-expanded={showAll} onClick={() => setShowAll((m) => !m)}>
                {showAll ? "Esconder" : "Mostrar"} {number(others.length)} fora de exercício (licenciados, suplentes que saíram, ex-membros)
              </button>
              {showAll && (
                <ul className="mt-3 grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
                  {others.map((m) => (
                    <li key={m.deputado.id} className="flex items-center gap-2">
                      <DeputyLink deputy={m.deputado} showParty={false} />
                      {m.situacao && <Badge>{m.situacao}</Badge>}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </Section>
      </div>
      <HowToCite
        title={`${p.sigla} — ${p.nome} na ${period}`}
        resources={[...SOURCES.partidos, ...SOURCES.deputados, ...SOURCES.votacoes]}
        years={termYears(terms, d.legislatura)}
        effective={{ legislatura: d.legislatura }}
      />
    </>
  );
}

function MigrationList({ title: title, description: description, items: items, prefix: prefix }: { title: string; description: string; items: Migration[]; prefix: string }) {
  return (
    <Section title={`${title} (${number(items.length)})`} description={description}>
      {items.length === 0 ? (
        <p className="muted text-sm">Nenhuma nesta legislatura.</p>
      ) : (
        <ul className="space-y-1.5 text-sm">
          {items.map((m, i) => (
            <li key={`${m.deputado.id}-${i}`} className="flex flex-wrap items-center justify-between gap-2">
              <span>
                <DeputyLink deputy={m.deputado} showParty={false} />
                <span className="muted ml-1 text-xs">
                  {prefix} {m.outroPartido ?? "sem partido"}
                </span>
              </span>
              <span className="muted text-xs tabular-nums">{data(m.data)}</span>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
