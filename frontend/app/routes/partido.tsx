import { useState } from "react";
import type { Route } from "./+types/partido";
import { DeputyLink } from "~/components/deputado";
import { SeriesLine } from "~/components/graficos";
import { MetricCard, Section, Badge, PageTitle, IndicatorValue, indicatorBase } from "~/components/ui";
import { fetchParty } from "~/server/partidos.server";
import { withCache } from "~/lib/cache-cliente";
import { data, index, monthYear, compactCurrency, number } from "~/lib/formato";
import type { Migration } from "~/types/partidos";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { previewDescription, partyPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { ReportLink } from "~/components/relatorio";
import { termYears, SOURCES } from "~/lib/citacao";
import { useReferences } from "~/lib/use-referencias";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const term = new URL(request.url).searchParams.get("legislatura");
  return { detalhe: await fetchParty(request, id, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("partido", args);

export default function PartyPage({ loaderData }: Route.ComponentProps) {
  const { detalhe: d } = loaderData;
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
        titulo={`${p.sigla} — ${p.nome}`}
        descricao={previewDescription(preview)}
        imagem={previewImage("partidos", p.id, preview, { legislatura: d.legislatura })}
      />
      <PageTitle
        sobretitulo={`Partido${d.numeroEleitoral ? ` · número ${d.numeroEleitoral}` : ""} · ${period}`}
        titulo={`${p.sigla} — ${p.nome}`}
        voltar={{ href: "/partidos", texto: "Partidos" }}
        acoes={<ReportLink recortes={[`partido:${p.id}`]} />}
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <MetricCard rotulo="Bancada" valor={number(p.bancada)} detalhe="deputados em exercício" />
          <MetricCard rotulo="Coesão média" valor={index(p.coesaoMedia)} detalhe="0 = dividida, 1 = unânime" metrica="coesao" periodo={period} />
          <MetricCard
            rotulo="Alinhamento com o governo"
            valor={<IndicatorValue indicador={p.alinhamentoGoverno} />}
            detalhe={indicatorBase(p.alinhamentoGoverno) && `${indicatorBase(p.alinhamentoGoverno)} orientações`}
            metrica="alinhamentoGoverno"
            periodo={period}
          />
          <MetricCard
            rotulo="Gasto médio por deputado"
            valor={compactCurrency(p.gastoMedioPorDeputado)}
            detalhe={`total do partido: ${compactCurrency(p.gastoTotal)}`}
            metrica="gasto"
            periodo={period}
          />
        </div>

        {d.bancadaNoTempo.length > 1 && (
          <Section titulo="Bancada ao longo do tempo" descricao="Deputados em exercício no primeiro dia de cada mês.">
            <SeriesLine
              pontos={d.bancadaNoTempo.map((b) => ({ x: b.mes, y: b.deputados }))}
              formatar={(v) => number(Math.round(v))}
              rotuloX={monthYear}
            />
          </Section>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          <MigrationList titulo="Entradas" descricao="Deputados que vieram de outro partido." itens={d.entradas} prefixo="veio do" />
          <MigrationList titulo="Saídas" descricao="Deputados que foram para outro partido." itens={d.saidas} prefixo="foi para o" />
        </div>

        <Section titulo={`Membros (${number(d.membros.length)})`} descricao="Deputados com mandato pelo partido na legislatura.">
          <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {inOffice.map((m) => (
              <li key={m.deputado.id}>
                <DeputyLink deputado={m.deputado} mostrarPartido={false} />
                <span className="suave ml-1 text-xs">{m.deputado.uf}</span>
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
                      <DeputyLink deputado={m.deputado} mostrarPartido={false} />
                      {m.situacao && <Badge>{m.situacao}</Badge>}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </Section>
      </div>
      <HowToCite titulo={`${p.sigla} — ${p.nome} na ${period}`} recursos={[...SOURCES.partidos, ...SOURCES.deputados, ...SOURCES.votacoes]} anos={termYears(terms, d.legislatura)} efetivos={{ legislatura: d.legislatura }} />
    </>
  );
}

function MigrationList({ titulo: title, descricao: description, itens: items, prefixo: prefix }: { titulo: string; descricao: string; itens: Migration[]; prefixo: string }) {
  return (
    <Section titulo={`${title} (${number(items.length)})`} descricao={description}>
      {items.length === 0 ? (
        <p className="suave text-sm">Nenhuma nesta legislatura.</p>
      ) : (
        <ul className="space-y-1.5 text-sm">
          {items.map((m, i) => (
            <li key={`${m.deputado.id}-${i}`} className="flex flex-wrap items-center justify-between gap-2">
              <span>
                <DeputyLink deputado={m.deputado} mostrarPartido={false} />
                <span className="suave ml-1 text-xs">
                  {prefix} {m.outroPartido ?? "sem partido"}
                </span>
              </span>
              <span className="suave text-xs tabular-nums">{data(m.data)}</span>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
