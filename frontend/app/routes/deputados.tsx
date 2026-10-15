import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputados";
import { Avatar } from "~/components/deputado";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoMarcar, CampoSelecao, CampoTexto, filtrosAtivos, opcoesSiglas, rotuloDe } from "~/components/filtros";
import { IconeGrade, IconeLista } from "~/components/icones";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { ComoCalculamos, CopiarLink, TituloPagina, ValorIndicador } from "~/components/ui";
import { CartaoDeputado } from "~/routes/deputados/CartaoDeputado";
import { listarDeputados } from "~/server/deputados.server";
import { referencias } from "~/server/referencias.server";
import { moedaCompacta, numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { DeputadoListagem } from "~/types/deputados";
import { selecionar } from "~/lib/url";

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
  const [pagina, refs] = await Promise.all([listarDeputados(request, parametros), referencias(request)]);
  return { pagina, refs };
}

export const shouldRevalidate = seUrlMudou;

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
  const { pagina, refs } = loaderData;
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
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

  const ativos = filtrosAtivos(busca, [
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
    { param: "nome", rotulo: "Nome" },
    { param: "partido", rotulo: "Partido" },
    { param: "uf", rotulo: "UF" },
    { param: "sexo", rotulo: "Sexo", texto: (v) => rotuloDe(opcoesSexo, v.toUpperCase()) },
    { param: "emExercicio", rotulo: "Situação", texto: () => "em exercício" },
  ]);

  return (
    <>
      <title>Deputados — NexoPúblico</title>
      <TituloPagina
        titulo="Deputados"
        descricao="Gasto da cota, presença, fidelidade ao partido e alinhamento com o governo de cada deputado na legislatura."
        acoes={<CopiarLink />}
      />

      <BarraFiltros ativos={ativos} manter={["visao"]}>
        <CampoTexto nome="nome" rotulo="Nome" valor={busca.get("nome")} placeholder="Ex.: Silva" />
        <CampoSelecao nome="partido" rotulo="Partido" valor={busca.get("partido")} opcoes={opcoesSiglas(refs.partidos)} />
        <CampoSelecao nome="uf" rotulo="UF" valor={busca.get("uf")} opcoes={opcoesUf} todos="Todas" />
        <CampoSelecao nome="sexo" rotulo="Sexo" valor={busca.get("sexo")} opcoes={opcoesSexo} />
        <CampoSelecao nome="legislatura" rotulo="Legislatura" valor={legislatura} opcoes={opcoesLegislatura} todos={null} />
        <CampoMarcar nome="emExercicio" rotulo="Só em exercício" marcado={busca.get("emExercicio") === "true"} />
        <CampoSelecao nome="ordenarPor" rotulo="Ordenar por" valor={ordenarPor} opcoes={ORDENACOES} todos={null} />
        <CampoSelecao
          nome="ordem"
          rotulo="Ordem"
          valor={busca.get("ordem")}
          todos="Padrão"
          opcoes={[
            { valor: "desc", texto: "Maior primeiro / Z–A" },
            { valor: "asc", texto: "Menor primeiro / A–Z" },
          ]}
        />
      </BarraFiltros>

      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <Contagem total={pagina.total} singular="deputado" plural="deputados" />
        <div className="flex flex-wrap items-center gap-2">
          <div className="inline-flex rounded-lg border border-slate-300 p-0.5 dark:border-slate-700" role="group" aria-label="Visão">
            {(["grade", "tabela"] as const).map((v) => (
              <Link
                key={v}
                to={linkCom({ visao: v === "grade" ? null : v, pagina: busca.get("pagina") })}
                preventScrollReset
                aria-current={visao === v ? "true" : undefined}
                className={`inline-flex items-center gap-1.5 rounded-md px-2.5 py-1 text-sm ${
                  visao === v ? "bg-slate-200 font-medium dark:bg-slate-700" : "suave hover:bg-slate-100 dark:hover:bg-slate-800"
                }`}
              >
                {v === "grade" ? <IconeGrade /> : <IconeLista />} {v === "grade" ? "Cartões" : "Tabela"}
              </Link>
            ))}
          </div>
          <ExportarCsv itens={pagina.itens} colunas={colunas} arquivo={`deputados-pagina-${pagina.pagina}`} />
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

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
