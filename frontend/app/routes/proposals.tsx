/**
 * Legislative proposals list: text search, filters (kind, topic, situation, period) and sorting.
 *
 * @module ~/routes/proposals
 * @layer presentation
 * @route /proposicoes
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proposals";
import { FilterBar, PeriodField, SelectField, TextField, acronymOptions, labelOf, type FilterDefinition } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { HowWeCalculate, Badge, PageTitle } from "~/components/ui";
import { FollowButton } from "~/components/account";
import { listProposals } from "~/server/proposals.server";
import { withCache } from "~/lib/client-cache";
import { data, number } from "~/lib/format";
import type { LegislativeProposal } from "~/types/proposals";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-references";
import { FeedLink, PageMeta } from "~/components/sharing";

const PARAMETERS = [
  "q",
  "tipo",
  "ano",
  "numero",
  "autor",
  "partidoAutor",
  "tema",
  "situacao",
  "orgao",
  "paradaHaDias",
  "apresentacaoInicio",
  "apresentacaoFim",
  "ordenarPor",
  "pagina",
] as const;

const KINDS = [
  { value: "PL", text: "PL — Projeto de Lei" },
  { value: "PLP", text: "PLP — Lei Complementar" },
  { value: "PEC", text: "PEC — Emenda à Constituição" },
  { value: "MPV", text: "MPV — Medida Provisória" },
  { value: "PDL", text: "PDL — Decreto Legislativo" },
  { value: "PRC", text: "PRC — Resolução" },
  { value: "REQ", text: "REQ — Requerimento" },
  { value: "RIC", text: "RIC — Requerimento de Informação" },
  { value: "INC", text: "INC — Indicação" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const parameters = select(new URL(request.url).searchParams, PARAMETERS);
  parameters.set("itens", "25");
  return { page: await listProposals(request, parameters) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("proposicoes", args);

const columns: Column<LegislativeProposal>[] = [
  {
    title: "Proposição",
    principal: true,
    cell: (p) => (
      <div className="max-w-2xl">
        <Link to={`/proposicoes/${p.id}`} className="link">
          {p.titulo}
        </Link>
        {p.primeiroAutor && <span className="muted ml-2 text-xs">{p.primeiroAutor}</span>}
        {p.ementa && <p className="muted line-clamp-2 text-xs">{p.ementa}</p>}
      </div>
    ),
    csv: (p) => p.titulo,
  },
  { title: "Ementa", cell: () => null, csvOnly: true, csv: (p) => p.ementa },
  { title: "Autor", cell: () => null, csvOnly: true, csv: (p) => p.primeiroAutor },
  { title: "Apresentação", cell: (p) => <span className="tabular-nums">{data(p.apresentacao)}</span>, csv: (p) => p.apresentacao?.slice(0, 10) },
  {
    title: "Situação",
    className: "hidden lg:table-cell",
    cell: (p) => (
      <div className="max-w-56">
        {/* The Chamber leaves recently filed proposals without a situation until the first dispatch. */}
        {p.situacao ? <div>{p.situacao}</div> : <div className="muted">Sem situação informada</div>}
        {p.orgaoAtual && <div className="muted text-xs">{p.orgaoAtual}</div>}
      </div>
    ),
    csv: (p) => p.situacao,
  },
  { title: "Órgão atual", cell: () => null, csvOnly: true, csv: (p) => p.orgaoAtual },
  {
    title: "Parada há",
    align: "right",
    cell: (p) =>
      p.diasSemMovimentacao == null ? (
        "—"
      ) : (
        <span className={p.diasSemMovimentacao > 365 ? "font-medium" : ""}>{number(p.diasSemMovimentacao)} dias</span>
      ),
    csv: (p) => p.diasSemMovimentacao,
  },
];

export default function LegislativeProposals({ loaderData }: Route.ComponentProps) {
  const { page } = loaderData;
  const refs = useReferences();
  const [search] = useSearchParams();
  const themeOptions = refs.temas.map((t) => ({ value: t.id, text: t.nome }));
  const situationOptions = refs.situacoesProposicao.filter((s) => !s.nome.startsWith("<")).map((s) => ({ value: s.id, text: s.nome }));
  const bodyOptions = refs.comissoes.map((c) => ({ value: c.id, text: `${c.sigla} — ${c.nome}` }));
  const filters: FilterDefinition[] = [
    { param: "q", label: "Texto" },
    { param: "tipo", label: "Tipo" },
    { param: "ano", label: "Ano" },
    { param: "numero", label: "Número" },
    { param: "autor", label: "Autor (id)" },
    { param: "partidoAutor", label: "Partido do autor" },
    { param: "tema", label: "Tema", text: (v) => labelOf(themeOptions, v) },
    { param: "situacao", label: "Situação", text: (v) => labelOf(situationOptions, v) },
    { param: "orgao", label: "Órgão", text: (v) => labelOf(bodyOptions, v).split(" — ")[0] },
    { param: "paradaHaDias", label: "Parada há", text: (v) => `${v}+ dias` },
    { param: "apresentacaoInicio", label: "Apresentada de", text: data },
    { param: "apresentacaoFim", label: "Apresentada até", text: data },
  ];
  const theme = search.get("tema");
  const themeFeed = theme && /^\d{1,6}$/.test(theme) ? `/feeds/temas/${theme}.xml` : null;
  const sortBy = search.get("ordenarPor") ?? (search.get("q") ? "relevancia" : "apresentacao");

  return (
    <>
      <PageMeta title="Proposições" feed={themeFeed ? { path: themeFeed, title: "Proposições deste tema" } : undefined} />
      <PageTitle
        title="Proposições"
        description="Projetos de lei, emendas à Constituição, medidas provisórias e demais proposições. Sem tipo escolhido, aparecem só as que podem virar lei."
        actions={
          themeFeed ? (
            <>
              <FollowButton
                kind="TEMA"
                target={theme!}
                description={`Receber por e-mail as proposições novas sobre ${labelOf(themeOptions, theme!)}.`}
              />
              <FeedLink path={themeFeed} description="As 50 proposições mais recentes deste tema." />
            </>
          ) : undefined
        }
      />

      <FilterBar filters={filters} keep={[]}>
        <TextField
          name="q"
          label="Busca na ementa"
          placeholder={'Ex.: "saúde mental" -escola'}
          maxLength={200}
          className="sm:col-span-2 md:col-span-3 lg:col-span-2 xl:col-span-3"
        />
        <SelectField name="tipo" label="Tipo" all="Podem virar lei" options={KINDS} />
        <TextField name="ano" label="Ano" kind="number" placeholder="Ex.: 2024" />
        <TextField name="numero" label="Número" kind="number" />
        <SelectField name="tema" label="Tema" options={themeOptions} />
        <SelectField name="partidoAutor" label="Partido do autor" options={acronymOptions(refs.partidos)} />
        <SelectField name="situacao" label="Situação" all="Todas" options={situationOptions} />
        <SelectField name="orgao" label="Está no órgão" options={bodyOptions} />
        <TextField name="paradaHaDias" label="Parada há mais de (dias)" kind="number" />
        <PeriodField names={["apresentacaoInicio", "apresentacaoFim"]} label="Apresentada em" nativeLabels={["Apresentada de", "até"]} />
        <SelectField
          name="ordenarPor"
          label="Ordenar por"
          value={sortBy}
          all={null}
          options={[
            ...(search.get("q") ? [{ value: "relevancia", text: "Relevância" }] : []),
            { value: "apresentacao", text: "Mais recentes" },
            { value: "ultimaTramitacao", text: "Última movimentação" },
          ]}
        />
        {search.get("autor") && <input type="hidden" name="autor" value={search.get("autor")!} />}
      </FilterBar>

      <ListingSection
        page={page}
        columns={columns}
        rowKey={(p) => p.id}
        caption="Proposições"
        count={["proposição", "proposições"]}
        csv="proposicoes"
        actions={
          <span className="muted inline-flex items-center gap-1 text-xs">
            Tempo parado <HowWeCalculate metric="tramitacao" />
          </span>
        }
        above={
          search.get("q") && (
            <p className="muted mb-3 text-xs">
              Dica: use aspas para frases exatas (<Badge>"reforma tributária"</Badge>) e hífen para excluir palavras (<Badge>-emenda</Badge>).
            </p>
          )
        }
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
