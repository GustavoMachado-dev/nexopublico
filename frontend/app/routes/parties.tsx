/**
 * Parties list: caucus size, cohesion, alignment with the Government and average spending per deputy.
 *
 * @module ~/routes/parties
 * @layer presentation
 * @route /partidos
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/parties";
import { Empty } from "~/components/states";
import { IndexBar } from "~/components/charts";
import { ExportCsv, Table, type Column } from "~/components/table";
import { HowWeCalculate, Section, PageTitle, IndicatorValue } from "~/components/ui";
import { QuickFilter } from "~/components/filters";
import { listParties } from "~/server/parties.server";
import { withCache } from "~/lib/client-cache";
import { index, compactCurrency, number } from "~/lib/format";
import { useReferences } from "~/lib/use-references";
import type { Party } from "~/types/parties";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { termYears, SOURCES } from "~/lib/citation";

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  return { parties: await listParties(request, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("partidos", args);

/** Few items: sorting is done right here, from the URL. */
const ORDERS: Record<string, (p: Party) => number | string> = {
  sigla: (p) => p.sigla,
  bancada: (p) => p.bancada,
  coesao: (p) => p.coesaoMedia ?? -1,
  alinhamento: (p) => p.alinhamentoGoverno.percentual ?? -1,
  gastoMedio: (p) => p.gastoMedioPorDeputado ?? -1,
};

const columns: Column<Party>[] = [
  {
    title: "Partido",
    principal: true,
    sortKey: "sigla",
    cell: (p) => (
      <div>
        <Link to={`/partidos/${p.id}`} className="link">
          {p.sigla}
        </Link>
        <div className="muted text-xs">{p.nome}</div>
      </div>
    ),
    csv: (p) => p.sigla,
  },
  { title: "Nome", cell: () => null, csvOnly: true, csv: (p) => p.nome },
  { title: "Bancada", sortKey: "bancada", align: "right", cell: (p) => number(p.bancada), csv: (p) => p.bancada },
  {
    title: "Coesão média",
    sortKey: "coesao",
    align: "right",
    cell: (p) => <IndexBar value={p.coesaoMedia} text={index(p.coesaoMedia)} />,
    csv: (p) => p.coesaoMedia,
  },
  {
    title: "Alinhamento com o governo",
    sortKey: "alinhamento",
    align: "right",
    cell: (p) => <IndicatorValue indicator={p.alinhamentoGoverno} />,
    csv: (p) => p.alinhamentoGoverno.percentual,
  },
  {
    title: "Gasto médio por deputado",
    sortKey: "gastoMedio",
    align: "right",
    className: "hidden lg:table-cell",
    cell: (p) => compactCurrency(p.gastoMedioPorDeputado),
    csv: (p) => p.gastoMedioPorDeputado,
  },
];

export default function Parties({ loaderData }: Route.ComponentProps) {
  const { parties: parties } = loaderData;
  const { legislaturas: terms, legislaturaAtual: currentTerm } = useReferences();
  const [search] = useSearchParams();
  const field = search.get("ordenarPor") && ORDERS[search.get("ordenarPor")!] ? search.get("ordenarPor")! : "bancada";
  const order = search.get("ordem") === "asc" || (!search.get("ordem") && field === "sigla") ? "asc" : "desc";
  const key = ORDERS[field];
  const sorted = [...parties].sort((a, b) => {
    const x = key(a);
    const y = key(b);
    const r = typeof x === "string" ? x.localeCompare(String(y)) : x - (y as number);
    return order === "asc" ? r : -r;
  });
  const term = search.get("legislatura") ?? String(currentTerm);

  return (
    <>
      <PageMeta title="Partidos" />
      <PageTitle
        title="Partidos"
        description="Tamanho da bancada, quanto o partido vota unido, alinhamento com o governo e gasto médio da cota por deputado."
        actions={
          <QuickFilter
            name="legislatura"
            label="Legislatura"
            value={String(term)}
            options={terms.map((l) => ({ value: String(l.id), text: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})` }))}
          />
        }
      />
      <Section
        title={`${number(parties.length)} partidos com deputados na ${term}ª legislatura`}
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            Bancada: deputados no exercício do mandato (ao fim, nas legislaturas encerradas). Coesão <HowWeCalculate metric="coesao" /> Alinhamento:
            orientações do partido iguais às do Governo <HowWeCalculate metric="alinhamentoGoverno" />
          </span>
        }
        actions={<ExportCsv items={sorted} columns={columns} file={`partidos-${term}`} />}
      >
        {parties.length === 0 ? (
          <Empty title="Sem partidos nesta legislatura" suggestion={null} />
        ) : (
          <Table items={sorted} columns={columns} rowKey={(p) => p.id} sorting={{ field: field, order: order }} caption="Partidos" />
        )}
      </Section>
      <HowToCite
        title={`Partidos na ${term}ª legislatura`}
        resources={[...SOURCES.partidos, ...SOURCES.deputados, ...SOURCES.votacoes, ...SOURCES.despesas]}
        years={termYears(terms, Number(term))}
        effective={{ legislatura: term }}
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
