import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputados";
import { Avatar, DeputyCard } from "~/components/deputado";
import { Empty } from "~/components/estados";
import { Alternation, FilterBar, CheckboxField, SortField, SegmentedField, SelectField, TextField, acronymOptions, labelOf, type FilterDefinition } from "~/components/filtros";
import { IconGrid, IconList } from "~/components/icones";
import { ListingActions, Count, Pagination, Table, type Column } from "~/components/tabela";
import { HowWeCalculate, PageTitle, IndicatorValue } from "~/components/ui";
import { listDeputies } from "~/server/deputados.server";
import { withCache } from "~/lib/cache-cliente";
import { compactCurrency, number } from "~/lib/formato";
import type { DeputyListing } from "~/types/deputados";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-referencias";
import { PageMeta } from "~/components/compartilhamento";

const PARAMETERS = ["legislatura", "nome", "partido", "uf", "sexo", "emExercicio", "ordenarPor", "ordem", "pagina"] as const;

const SORTINGS = [
  { valor: "nome", texto: "Nome" },
  { valor: "gasto", texto: "Gasto" },
  { valor: "presenca", texto: "Presença" },
  { valor: "fidelidade", texto: "Fidelidade ao partido" },
  { valor: "alinhamentoGoverno", texto: "Alinhamento com o governo" },
  { valor: "proposicoes", texto: "Proposições" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const parameters = select(search, PARAMETERS);
  parameters.set("itens", "24");
  return { pagina: await listDeputies(request, parameters) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputados", args);

const columns: Column<DeputyListing>[] = [
  {
    titulo: "Deputado",
    principal: true,
    ordenar: "nome",
    celula: (d) => (
      <Link to={`/deputados/${d.id}`} className="flex items-center gap-2.5 font-medium hover:underline">
        <Avatar name={d.nome} photoUrl={d.urlFoto} size="p" />
        <span>
          {d.nome}
          {d.situacao && d.situacao !== "Exercício" && <span className="suave ml-1.5 text-xs font-normal">({d.situacao})</span>}
        </span>
      </Link>
    ),
    csv: (d) => d.nome,
  },
  { titulo: "Partido", celula: (d) => d.partido ?? "—", csv: (d) => d.partido },
  { titulo: "UF", celula: (d) => d.uf ?? "—", csv: (d) => d.uf },
  {
    titulo: "Gasto",
    ordenar: "gasto",
    alinhar: "direita",
    celula: (d) => compactCurrency(d.metricas.gasto),
    csv: (d) => d.metricas.gasto,
  },
  {
    titulo: "Presença",
    ordenar: "presenca",
    alinhar: "direita",
    celula: (d) => <IndicatorValue indicator={d.metricas.presencaVotacoes} />,
    csv: (d) => d.metricas.presencaVotacoes.percentual,
  },
  {
    titulo: "Fidelidade",
    ordenar: "fidelidade",
    alinhar: "direita",
    celula: (d) => <IndicatorValue indicator={d.metricas.fidelidadePartidaria} />,
    csv: (d) => d.metricas.fidelidadePartidaria.percentual,
  },
  {
    titulo: "Alinh. governo",
    ordenar: "alinhamentoGoverno",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (d) => <IndicatorValue indicator={d.metricas.alinhamentoGoverno} />,
    csv: (d) => d.metricas.alinhamentoGoverno.percentual,
  },
  {
    titulo: "Proposições",
    ordenar: "proposicoes",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (d) => number(d.metricas.proposicoesApresentadas),
    csv: (d) => d.metricas.proposicoesApresentadas,
  },
];

export default function Deputies({ loaderData }: Route.ComponentProps) {
  const { pagina: page } = loaderData;
  const refs = useReferences();
  const [search] = useSearchParams();
  const view = search.get("visao") === "tabela" ? "tabela" : "grade";
  const term = search.get("legislatura") ?? String(refs.legislaturaAtual);
  const sortBy = search.get("ordenarPor");
  const order = (search.get("ordem") as "asc" | "desc" | null) ?? (!sortBy || sortBy === "nome" ? "asc" : "desc");

  const termOptions = refs.legislaturas.map((l) => ({
    valor: String(l.id),
    texto: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})`,
  }));
  const stateOptions = refs.ufs.map((u) => ({ valor: u.id, texto: u.nome }));
  const sexOptions = [
    { valor: "F", texto: "Mulheres" },
    { valor: "M", texto: "Homens" },
  ];

  const filters: FilterDefinition[] = [
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
    { param: "nome", rotulo: "Nome" },
    { param: "partido", rotulo: "Partido" },
    { param: "uf", rotulo: "UF" },
    { param: "sexo", rotulo: "Sexo", texto: (v) => labelOf(sexOptions, v.toUpperCase()) },
    { param: "emExercicio", rotulo: "Situação", texto: () => "em exercício" },
  ];

  return (
    <>
      <PageMeta titulo="Deputados" />
      <PageTitle
        titulo="Deputados"
        descricao="Gasto da cota, presença, fidelidade ao partido e alinhamento com o governo de cada deputado na legislatura."
      />

      <FilterBar filters={filters} keep={["visao"]}>
        <TextField name="nome" label="Nome" placeholder="Ex.: Silva" />
        <SelectField name="partido" label="Partido" options={acronymOptions(refs.partidos)} />
        <SelectField name="uf" label="UF" options={stateOptions} all="Todas" />
        <SegmentedField name="sexo" label="Sexo" options={sexOptions} />
        <SelectField name="legislatura" label="Legislatura" value={term} options={termOptions} all={null} />
        <CheckboxField name="emExercicio" label="Só em exercício" />
        <SelectField name="ordenarPor" label="Ordenar por" value={sortBy ?? "nome"} options={SORTINGS} all={null} />
        <SortField atual={order} alphabetical={!sortBy || sortBy === "nome"} />
      </FilterBar>

      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <Count total={page.total} singular="deputado" plural="deputados" />
        <div className="flex flex-wrap items-center gap-2">
          <Alternation
            label="Visão"
            options={(["grade", "tabela"] as const).map((v) => ({
              chave: v,
              texto: (
                <>
                  {v === "grade" ? <IconGrid /> : <IconList />} {v === "grade" ? "Cartões" : "Tabela"}
                </>
              ),
              mudancas: { visao: v === "grade" ? null : v, pagina: search.get("pagina") },
              ativa: view === v,
            }))}
          />
          <ListingActions itens={page.itens} colunas={columns} file={`deputados-pagina-${page.pagina}`} />
        </div>
      </div>

      {page.itens.length === 0 ? (
        <Empty />
      ) : view === "tabela" ? (
        <div className="cartao p-2">
          <Table itens={page.itens} colunas={columns} chave={(d) => d.id} sorting={{ campo: sortBy ?? "nome", ordem: order }} legenda="Deputados" />
        </div>
      ) : (
        <ul className="grid gap-6 sm:grid-cols-2 xl:grid-cols-4">
          {page.itens.map((d) => (
            <li key={d.id}>
              <DeputyCard d={d} />
            </li>
          ))}
        </ul>
      )}

      <Pagination pagina={page} />

      <div className="suave mt-6 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs">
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

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
