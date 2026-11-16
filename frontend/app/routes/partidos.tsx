import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/partidos";
import { Empty } from "~/components/estados";
import { IndexBar } from "~/components/graficos";
import { ExportCsv, Table, type Column } from "~/components/tabela";
import { HowWeCalculate, Section, PageTitle, IndicatorValue } from "~/components/ui";
import { QuickFilter } from "~/components/filtros";
import { listParties } from "~/server/partidos.server";
import { withCache } from "~/lib/cache-cliente";
import { index, compactCurrency, number } from "~/lib/formato";
import { useReferences } from "~/lib/use-referencias";
import type { Party } from "~/types/partidos";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { termYears, SOURCES } from "~/lib/citacao";

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  return { partidos: await listParties(request, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("partidos", args);

/** Poucos itens: a ordenação é feita aqui mesmo, a partir da URL. */
const ORDERS: Record<string, (p: Party) => number | string> = {
  sigla: (p) => p.sigla,
  bancada: (p) => p.bancada,
  coesao: (p) => p.coesaoMedia ?? -1,
  alinhamento: (p) => p.alinhamentoGoverno.percentual ?? -1,
  gastoMedio: (p) => p.gastoMedioPorDeputado ?? -1,
};

const columns: Column<Party>[] = [
  {
    titulo: "Partido",
    principal: true,
    ordenar: "sigla",
    celula: (p) => (
      <div>
        <Link to={`/partidos/${p.id}`} className="link">
          {p.sigla}
        </Link>
        <div className="suave text-xs">{p.nome}</div>
      </div>
    ),
    csv: (p) => p.sigla,
  },
  { titulo: "Nome", celula: () => null, somenteCsv: true, csv: (p) => p.nome },
  { titulo: "Bancada", ordenar: "bancada", alinhar: "direita", celula: (p) => number(p.bancada), csv: (p) => p.bancada },
  {
    titulo: "Coesão média",
    ordenar: "coesao",
    alinhar: "direita",
    celula: (p) => <IndexBar valor={p.coesaoMedia} texto={index(p.coesaoMedia)} />,
    csv: (p) => p.coesaoMedia,
  },
  {
    titulo: "Alinhamento com o governo",
    ordenar: "alinhamento",
    alinhar: "direita",
    celula: (p) => <IndicatorValue indicador={p.alinhamentoGoverno} />,
    csv: (p) => p.alinhamentoGoverno.percentual,
  },
  {
    titulo: "Gasto médio por deputado",
    ordenar: "gastoMedio",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (p) => compactCurrency(p.gastoMedioPorDeputado),
    csv: (p) => p.gastoMedioPorDeputado,
  },
];

export default function Parties({ loaderData }: Route.ComponentProps) {
  const { partidos: parties } = loaderData;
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
      <PageMeta titulo="Partidos" />
      <PageTitle
        titulo="Partidos"
        descricao="Tamanho da bancada, quanto o partido vota unido, alinhamento com o governo e gasto médio da cota por deputado."
        acoes={
          <QuickFilter
            nome="legislatura"
            rotulo="Legislatura"
            valor={String(term)}
            opcoes={terms.map((l) => ({ valor: String(l.id), texto: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})` }))}
          />
        }
      />
      <Section
        titulo={`${number(parties.length)} partidos com deputados na ${term}ª legislatura`}
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Bancada: deputados no exercício do mandato (ao fim, nas legislaturas encerradas). Coesão <HowWeCalculate metrica="coesao" /> Alinhamento: orientações do partido
            iguais às do Governo <HowWeCalculate metrica="alinhamentoGoverno" />
          </span>
        }
        acoes={<ExportCsv itens={sorted} colunas={columns} arquivo={`partidos-${term}`} />}
      >
        {parties.length === 0 ? (
          <Empty titulo="Sem partidos nesta legislatura" sugestao={null} />
        ) : (
          <Table itens={sorted} colunas={columns} chave={(p) => p.id} ordenacao={{ campo: field, ordem: order }} legenda="Partidos" />
        )}
      </Section>
      <HowToCite titulo={`Partidos na ${term}ª legislatura`} recursos={[...SOURCES.partidos, ...SOURCES.deputados, ...SOURCES.votacoes, ...SOURCES.despesas]} anos={termYears(terms, Number(term))} efetivos={{ legislatura: term }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
