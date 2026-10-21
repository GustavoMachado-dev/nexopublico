import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputados";
import { Avatar, CartaoDeputado } from "~/components/deputado";
import { Vazio } from "~/components/estados";
import { Alternancia, BarraFiltros, CampoMarcar, CampoOrdem, CampoSegmentado, CampoSelecao, CampoTexto, opcoesSiglas, rotuloDe, type DefinicaoFiltro } from "~/components/filtros";
import { IconeGrade, IconeLista } from "~/components/icones";
import { AcoesListagem, Contagem, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { ComoCalculamos, TituloPagina, ValorIndicador } from "~/components/ui";
import { listarDeputados } from "~/server/deputados.server";
import { comCache } from "~/lib/cache-cliente";
import { moedaCompacta, numero } from "~/lib/formato";
import type { DeputadoListagem } from "~/types/deputados";
import { selecionar } from "~/lib/url";
import { useReferencias } from "~/lib/use-referencias";
import { MetaPagina } from "~/components/compartilhamento";

const PARAMETROS = ["legislatura", "nome", "partido", "uf", "sexo", "emExercicio", "ordenarPor", "ordem", "pagina"] as const;

const ORDENACOES = [
  { valor: "nome", texto: "Nome" },
  { valor: "gasto", texto: "Gasto" },
  { valor: "presenca", texto: "Presença" },
  { valor: "fidelidade", texto: "Fidelidade ao partido" },
  { valor: "alinhamentoGoverno", texto: "Alinhamento com o governo" },
  { valor: "proposicoes", texto: "Proposições" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const parametros = selecionar(busca, PARAMETROS);
  parametros.set("itens", "24");
  return { pagina: await listarDeputados(request, parametros) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputados", args);

const colunas: Coluna<DeputadoListagem>[] = [
  {
    titulo: "Deputado",
    principal: true,
    ordenar: "nome",
    celula: (d) => (
      <Link to={`/deputados/${d.id}`} className="flex items-center gap-2.5 font-medium hover:underline">
        <Avatar nome={d.nome} urlFoto={d.urlFoto} tamanho="p" />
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
    celula: (d) => moedaCompacta(d.metricas.gasto),
    csv: (d) => d.metricas.gasto,
  },
  {
    titulo: "Presença",
    ordenar: "presenca",
    alinhar: "direita",
    celula: (d) => <ValorIndicador indicador={d.metricas.presencaVotacoes} />,
    csv: (d) => d.metricas.presencaVotacoes.percentual,
  },
  {
    titulo: "Fidelidade",
    ordenar: "fidelidade",
    alinhar: "direita",
    celula: (d) => <ValorIndicador indicador={d.metricas.fidelidadePartidaria} />,
    csv: (d) => d.metricas.fidelidadePartidaria.percentual,
  },
  {
    titulo: "Alinh. governo",
    ordenar: "alinhamentoGoverno",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (d) => <ValorIndicador indicador={d.metricas.alinhamentoGoverno} />,
    csv: (d) => d.metricas.alinhamentoGoverno.percentual,
  },
  {
    titulo: "Proposições",
    ordenar: "proposicoes",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (d) => numero(d.metricas.proposicoesApresentadas),
    csv: (d) => d.metricas.proposicoesApresentadas,
  },
];

export default function Deputados({ loaderData }: Route.ComponentProps) {
  const { pagina } = loaderData;
  const refs = useReferencias();
  const [busca] = useSearchParams();
  const visao = busca.get("visao") === "tabela" ? "tabela" : "grade";
  const legislatura = busca.get("legislatura") ?? String(refs.legislaturaAtual);
  const ordenarPor = busca.get("ordenarPor");
  const ordem = (busca.get("ordem") as "asc" | "desc" | null) ?? (!ordenarPor || ordenarPor === "nome" ? "asc" : "desc");

  const opcoesLegislatura = refs.legislaturas.map((l) => ({
    valor: String(l.id),
    texto: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})`,
  }));
  const opcoesUf = refs.ufs.map((u) => ({ valor: u.id, texto: u.nome }));
  const opcoesSexo = [
    { valor: "F", texto: "Mulheres" },
    { valor: "M", texto: "Homens" },
  ];

  const filtros: DefinicaoFiltro[] = [
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
    { param: "nome", rotulo: "Nome" },
    { param: "partido", rotulo: "Partido" },
    { param: "uf", rotulo: "UF" },
    { param: "sexo", rotulo: "Sexo", texto: (v) => rotuloDe(opcoesSexo, v.toUpperCase()) },
    { param: "emExercicio", rotulo: "Situação", texto: () => "em exercício" },
  ];

  return (
    <>
      <MetaPagina titulo="Deputados" />
      <TituloPagina
        titulo="Deputados"
        descricao="Gasto da cota, presença, fidelidade ao partido e alinhamento com o governo de cada deputado na legislatura."
      />

      <BarraFiltros filtros={filtros} manter={["visao"]}>
        <CampoTexto nome="nome" rotulo="Nome" placeholder="Ex.: Silva" />
        <CampoSelecao nome="partido" rotulo="Partido" opcoes={opcoesSiglas(refs.partidos)} />
        <CampoSelecao nome="uf" rotulo="UF" opcoes={opcoesUf} todos="Todas" />
        <CampoSegmentado nome="sexo" rotulo="Sexo" opcoes={opcoesSexo} />
        <CampoSelecao nome="legislatura" rotulo="Legislatura" valor={legislatura} opcoes={opcoesLegislatura} todos={null} />
        <CampoMarcar nome="emExercicio" rotulo="Só em exercício" />
        <CampoSelecao nome="ordenarPor" rotulo="Ordenar por" valor={ordenarPor ?? "nome"} opcoes={ORDENACOES} todos={null} />
        <CampoOrdem atual={ordem} alfabetica={!ordenarPor || ordenarPor === "nome"} />
      </BarraFiltros>

      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <Contagem total={pagina.total} singular="deputado" plural="deputados" />
        <div className="flex flex-wrap items-center gap-2">
          <Alternancia
            rotulo="Visão"
            opcoes={(["grade", "tabela"] as const).map((v) => ({
              chave: v,
              texto: (
                <>
                  {v === "grade" ? <IconeGrade /> : <IconeLista />} {v === "grade" ? "Cartões" : "Tabela"}
                </>
              ),
              mudancas: { visao: v === "grade" ? null : v, pagina: busca.get("pagina") },
              ativa: visao === v,
            }))}
          />
          <AcoesListagem itens={pagina.itens} colunas={colunas} arquivo={`deputados-pagina-${pagina.pagina}`} />
        </div>
      </div>

      {pagina.itens.length === 0 ? (
        <Vazio />
      ) : visao === "tabela" ? (
        <div className="cartao p-2">
          <Tabela itens={pagina.itens} colunas={colunas} chave={(d) => d.id} ordenacao={{ campo: ordenarPor ?? "nome", ordem }} legenda="Deputados" />
        </div>
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
          {pagina.itens.map((d) => (
            <li key={d.id}>
              <CartaoDeputado d={d} />
            </li>
          ))}
        </ul>
      )}

      <Paginacao pagina={pagina} />

      <div className="suave mt-6 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs">
        <span>Métricas da {legislatura}ª legislatura. Gasto: total da cota na legislatura.</span>
        <span className="inline-flex items-center gap-1">
          Presença <ComoCalculamos metrica="presencaVotacoes" />
        </span>
        <span className="inline-flex items-center gap-1">
          Fidelidade <ComoCalculamos metrica="fidelidadePartidaria" />
        </span>
        <span className="inline-flex items-center gap-1">
          Alinhamento <ComoCalculamos metrica="alinhamentoGoverno" />
        </span>
      </div>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
