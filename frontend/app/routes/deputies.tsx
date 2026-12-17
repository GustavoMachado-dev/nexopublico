/**
 * Deputies list: search, filters (term, party, state, situation), sorting and the metrics of each deputy.
 *
 * @module ~/routes/deputies
 * @layer presentation
 * @route /deputados
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputies";
import { Avatar, DeputyCard } from "~/components/deputy";
import { Empty } from "~/components/states";
import {
  Alternation,
  FilterBar,
  CheckboxField,
  SortField,
  SegmentedField,
  SelectField,
  TextField,
  acronymOptions,
  labelOf,
  type FilterDefinition,
} from "~/components/filters";
import { IconGrid, IconList } from "~/components/icons";
import { ListingActions, Count, Pagination, Table, type Column } from "~/components/table";
import { HowWeCalculate, PageTitle, IndicatorValue } from "~/components/ui";
import { listDeputies } from "~/server/deputies.server";
import { withCache } from "~/lib/client-cache";
import { compactCurrency, number } from "~/lib/format";
import type { DeputyListing } from "~/types/deputies";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-references";
import { PageMeta } from "~/components/sharing";

const PARAMETERS = ["legislatura", "nome", "partido", "uf", "sexo", "emExercicio", "ordenarPor", "ordem", "pagina"] as const;

const SORTINGS = [
  { value: "nome", text: "Nome" },
  { value: "gasto", text: "Gasto" },
  { value: "presenca", text: "Presença" },
  { value: "fidelidade", text: "Fidelidade ao partido" },
  { value: "alinhamentoGoverno", text: "Alinhamento com o governo" },
  { value: "proposicoes", text: "Proposições" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const parameters = select(search, PARAMETERS);
  parameters.set("itens", "24");
  return { page: await listDeputies(request, parameters) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputados", args);

const columns: Column<DeputyListing>[] = [
  {
    title: "Deputado",
    principal: true,
    sortKey: "nome",
    cell: (d) => (
      <Link to={`/deputados/${d.id}`} className="flex items-center gap-2.5 font-medium hover:underline">
        <Avatar name={d.nome} photoUrl={d.urlFoto} size="p" />
        <span>
          {d.nome}
          {d.situacao && d.situacao !== "Exercício" && <span className="muted ml-1.5 text-xs font-normal">({d.situacao})</span>}
        </span>
      </Link>
    ),
    csv: (d) => d.nome,
  },
  { title: "Partido", cell: (d) => d.partido ?? "—", csv: (d) => d.partido },
  { title: "UF", cell: (d) => d.uf ?? "—", csv: (d) => d.uf },
  {
    title: "Gasto",
    sortKey: "gasto",
    align: "right",
    cell: (d) => compactCurrency(d.metricas.gasto),
    csv: (d) => d.metricas.gasto,
  },
  {
    title: "Presença",
    sortKey: "presenca",
    align: "right",
    cell: (d) => <IndicatorValue indicator={d.metricas.presencaVotacoes} />,
    csv: (d) => d.metricas.presencaVotacoes.percentual,
  },
  {
    title: "Fidelidade",
    sortKey: "fidelidade",
    align: "right",
    cell: (d) => <IndicatorValue indicator={d.metricas.fidelidadePartidaria} />,
    csv: (d) => d.metricas.fidelidadePartidaria.percentual,
  },
  {
    title: "Alinh. governo",
    sortKey: "alinhamentoGoverno",
    align: "right",
    className: "hidden lg:table-cell",
    cell: (d) => <IndicatorValue indicator={d.metricas.alinhamentoGoverno} />,
    csv: (d) => d.metricas.alinhamentoGoverno.percentual,
  },
  {
    title: "Proposições",
    sortKey: "proposicoes",
    align: "right",
    className: "hidden lg:table-cell",
    cell: (d) => number(d.metricas.proposicoesApresentadas),
    csv: (d) => d.metricas.proposicoesApresentadas,
  },
];

export default function Deputies({ loaderData }: Route.ComponentProps) {
  const { page } = loaderData;
  const refs = useReferences();
  const [search] = useSearchParams();
  const view = search.get("visao") === "tabela" ? "tabela" : "grade";
  const term = search.get("legislatura") ?? String(refs.legislaturaAtual);
  const sortBy = search.get("ordenarPor");
  const order = (search.get("ordem") as "asc" | "desc" | null) ?? (!sortBy || sortBy === "nome" ? "asc" : "desc");

  const termOptions = refs.legislaturas.map((l) => ({
    value: String(l.id),
    text: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})`,
  }));
  const stateOptions = refs.ufs.map((u) => ({ value: u.id, text: u.nome }));
  const sexOptions = [
    { value: "F", text: "Mulheres" },
    { value: "M", text: "Homens" },
  ];

  const filters: FilterDefinition[] = [
    { param: "legislatura", label: "Legislatura", text: (v) => `${v}ª` },
    { param: "nome", label: "Nome" },
    { param: "partido", label: "Partido" },
    { param: "uf", label: "UF" },
    { param: "sexo", label: "Sexo", text: (v) => labelOf(sexOptions, v.toUpperCase()) },
    { param: "emExercicio", label: "Situação", text: () => "em exercício" },
  ];

  return (
    <>
      <PageMeta title="Deputados" />
      <PageTitle
        title="Deputados"
        description="Gasto da cota, presença, fidelidade ao partido e alinhamento com o governo de cada deputado na legislatura."
      />

      <FilterBar filters={filters} keep={["visao"]}>
        <TextField name="nome" label="Nome" placeholder="Ex.: Silva" />
        <SelectField name="partido" label="Partido" options={acronymOptions(refs.partidos)} />
        <SelectField name="uf" label="UF" options={stateOptions} all="Todas" />
        <SegmentedField name="sexo" label="Sexo" options={sexOptions} />
        <SelectField name="legislatura" label="Legislatura" value={term} options={termOptions} all={null} />
        <CheckboxField name="emExercicio" label="Só em exercício" />
        <SelectField name="ordenarPor" label="Ordenar por" value={sortBy ?? "nome"} options={SORTINGS} all={null} />
        <SortField current={order} alphabetical={!sortBy || sortBy === "nome"} />
      </FilterBar>

      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <Count total={page.total} singular="deputado" plural="deputados" />
        <div className="flex flex-wrap items-center gap-2">
          <Alternation
            label="Visão"
            options={(["grade", "tabela"] as const).map((v) => ({
              paramKey: v,
              text: (
                <>
                  {v === "grade" ? <IconGrid /> : <IconList />} {v === "grade" ? "Cartões" : "Tabela"}
                </>
              ),
              changes: { visao: v === "grade" ? null : v, pagina: search.get("pagina") },
              active: view === v,
            }))}
          />
          <ListingActions items={page.itens} columns={columns} file={`deputados-pagina-${page.pagina}`} />
        </div>
      </div>

      {page.itens.length === 0 ? (
        <Empty />
      ) : view === "tabela" ? (
        <div className="card p-2">
          <Table items={page.itens} columns={columns} rowKey={(d) => d.id} sorting={{ field: sortBy ?? "nome", order }} caption="Deputados" />
        </div>
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2 sm:gap-6 xl:grid-cols-4">
          {page.itens.map((d) => (
            <li key={d.id}>
              <DeputyCard d={d} />
            </li>
          ))}
        </ul>
      )}

      <Pagination page={page} />

      <div className="muted mt-6 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs">
        <span>Métricas da {term}ª legislatura. Gasto: total da cota na legislatura.</span>
        <span className="inline-flex items-center gap-1">
          Presença <HowWeCalculate metric="presencaVotacoes" />
        </span>
        <span className="inline-flex items-center gap-1">
          Fidelidade <HowWeCalculate metric="fidelidadePartidaria" />
        </span>
        <span className="inline-flex items-center gap-1">
          Alinhamento <HowWeCalculate metric="alinhamentoGoverno" />
        </span>
      </div>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
