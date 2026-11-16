import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proposicoes";
import { FilterBar, PeriodField, SelectField, TextField, acronymOptions, labelOf, type FilterDefinition } from "~/components/filtros";
import { ListingSection, type Column } from "~/components/tabela";
import { HowWeCalculate, Badge, PageTitle } from "~/components/ui";
import { FollowButton } from "~/components/conta";
import { listProposals } from "~/server/proposicoes.server";
import { withCache } from "~/lib/cache-cliente";
import { data, number } from "~/lib/formato";
import type { LegislativeProposal } from "~/types/proposicoes";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-referencias";
import { FeedLink, PageMeta } from "~/components/compartilhamento";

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
  { valor: "PL", texto: "PL — Projeto de Lei" },
  { valor: "PLP", texto: "PLP — Lei Complementar" },
  { valor: "PEC", texto: "PEC — Emenda à Constituição" },
  { valor: "MPV", texto: "MPV — Medida Provisória" },
  { valor: "PDL", texto: "PDL — Decreto Legislativo" },
  { valor: "PRC", texto: "PRC — Resolução" },
  { valor: "REQ", texto: "REQ — Requerimento" },
  { valor: "RIC", texto: "RIC — Requerimento de Informação" },
  { valor: "INC", texto: "INC — Indicação" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const parameters = select(new URL(request.url).searchParams, PARAMETERS);
  parameters.set("itens", "25");
  return { pagina: await listProposals(request, parameters) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("proposicoes", args);

const columns: Column<LegislativeProposal>[] = [
  {
    titulo: "Proposição",
    principal: true,
    celula: (p) => (
      <div className="max-w-2xl">
        <Link to={`/proposicoes/${p.id}`} className="link">
          {p.titulo}
        </Link>
        {p.primeiroAutor && <span className="suave ml-2 text-xs">{p.primeiroAutor}</span>}
        {p.ementa && <p className="suave line-clamp-2 text-xs">{p.ementa}</p>}
      </div>
    ),
    csv: (p) => p.titulo,
  },
  { titulo: "Ementa", celula: () => null, somenteCsv: true, csv: (p) => p.ementa },
  { titulo: "Autor", celula: () => null, somenteCsv: true, csv: (p) => p.primeiroAutor },
  { titulo: "Apresentação", celula: (p) => <span className="tabular-nums">{data(p.apresentacao)}</span>, csv: (p) => p.apresentacao?.slice(0, 10) },
  {
    titulo: "Situação",
    classe: "hidden lg:table-cell",
    celula: (p) => (
      <div className="max-w-56">
        <div>{p.situacao ?? "—"}</div>
        {p.orgaoAtual && <div className="suave text-xs">{p.orgaoAtual}</div>}
      </div>
    ),
    csv: (p) => p.situacao,
  },
  { titulo: "Órgão atual", celula: () => null, somenteCsv: true, csv: (p) => p.orgaoAtual },
  {
    titulo: "Parada há",
    alinhar: "direita",
    celula: (p) =>
      p.diasSemMovimentacao == null ? (
        "—"
      ) : (
        <span className={p.diasSemMovimentacao > 365 ? "font-medium" : ""}>{number(p.diasSemMovimentacao)} dias</span>
      ),
    csv: (p) => p.diasSemMovimentacao,
  },
];

export default function LegislativeProposals({ loaderData }: Route.ComponentProps) {
  const { pagina: page } = loaderData;
  const refs = useReferences();
  const [search] = useSearchParams();
  const themeOptions = refs.temas.map((t) => ({ valor: t.id, texto: t.nome }));
  const situationOptions = refs.situacoesProposicao.filter((s) => !s.nome.startsWith("<")).map((s) => ({ valor: s.id, texto: s.nome }));
  const bodyOptions = refs.comissoes.map((c) => ({ valor: c.id, texto: `${c.sigla} — ${c.nome}` }));
  const filters: FilterDefinition[] = [
    { param: "q", rotulo: "Texto" },
    { param: "tipo", rotulo: "Tipo" },
    { param: "ano", rotulo: "Ano" },
    { param: "numero", rotulo: "Número" },
    { param: "autor", rotulo: "Autor (id)" },
    { param: "partidoAutor", rotulo: "Partido do autor" },
    { param: "tema", rotulo: "Tema", texto: (v) => labelOf(themeOptions, v) },
    { param: "situacao", rotulo: "Situação", texto: (v) => labelOf(situationOptions, v) },
    { param: "orgao", rotulo: "Órgão", texto: (v) => labelOf(bodyOptions, v).split(" — ")[0] },
    { param: "paradaHaDias", rotulo: "Parada há", texto: (v) => `${v}+ dias` },
    { param: "apresentacaoInicio", rotulo: "Apresentada de", texto: data },
    { param: "apresentacaoFim", rotulo: "Apresentada até", texto: data },
  ];
  const theme = search.get("tema");
  const themeFeed = theme && /^\d{1,6}$/.test(theme) ? `/feeds/temas/${theme}.xml` : null;
  const sortBy = search.get("ordenarPor") ?? (search.get("q") ? "relevancia" : "apresentacao");

  return (
    <>
      <PageMeta titulo="Proposições" feed={themeFeed ? { caminho: themeFeed, titulo: "Proposições deste tema" } : undefined} />
      <PageTitle
        titulo="Proposições"
        descricao="Projetos de lei, emendas à Constituição, medidas provisórias e demais proposições. Sem tipo escolhido, aparecem só as que podem virar lei."
        acoes={
          themeFeed ? (
            <>
              <FollowButton tipo="TEMA" alvo={theme!} descricao={`Receber por e-mail as proposições novas sobre ${labelOf(themeOptions, theme!)}.`} />
              <FeedLink caminho={themeFeed} descricao="As 50 proposições mais recentes deste tema." />
            </>
          ) : undefined
        }
      />

      <FilterBar filtros={filters} manter={[]}>
        <TextField
          nome="q"
          rotulo="Busca na ementa"
          placeholder={'Ex.: "saúde mental" -escola'}
          maxLength={200}
          className="sm:col-span-2 md:col-span-3 lg:col-span-2 xl:col-span-3"
        />
        <SelectField nome="tipo" rotulo="Tipo" todos="Podem virar lei" opcoes={KINDS} />
        <TextField nome="ano" rotulo="Ano" tipo="number" placeholder="Ex.: 2024" />
        <TextField nome="numero" rotulo="Número" tipo="number" />
        <SelectField nome="tema" rotulo="Tema" opcoes={themeOptions} />
        <SelectField nome="partidoAutor" rotulo="Partido do autor" opcoes={acronymOptions(refs.partidos)} />
        <SelectField nome="situacao" rotulo="Situação" todos="Todas" opcoes={situationOptions} />
        <SelectField nome="orgao" rotulo="Está no órgão" opcoes={bodyOptions} />
        <TextField nome="paradaHaDias" rotulo="Parada há mais de (dias)" tipo="number" />
        <PeriodField nomes={["apresentacaoInicio", "apresentacaoFim"]} rotulo="Apresentada em" rotulosNativos={["Apresentada de", "até"]} />
        <SelectField
          nome="ordenarPor"
          rotulo="Ordenar por"
          valor={sortBy}
          todos={null}
          opcoes={[
            ...(search.get("q") ? [{ valor: "relevancia", texto: "Relevância" }] : []),
            { valor: "apresentacao", texto: "Mais recentes" },
            { valor: "ultimaTramitacao", texto: "Última movimentação" },
          ]}
        />
        {search.get("autor") && <input type="hidden" name="autor" value={search.get("autor")!} />}
      </FilterBar>

      <ListingSection
        pagina={page}
        colunas={columns}
        chave={(p) => p.id}
        legenda="Proposições"
        contagem={["proposição", "proposições"]}
        csv="proposicoes"
        acoes={
          <span className="suave inline-flex items-center gap-1 text-xs">
            Tempo parado <HowWeCalculate metrica="tramitacao" />
          </span>
        }
        acima={
          search.get("q") && (
            <p className="suave mb-3 text-xs">
              Dica: use aspas para frases exatas (<Badge>"reforma tributária"</Badge>) e hífen para excluir palavras (<Badge>-emenda</Badge>).
            </p>
          )
        }
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
