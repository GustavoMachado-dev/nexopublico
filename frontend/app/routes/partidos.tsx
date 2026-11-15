import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/partidos";
import { Vazio } from "~/components/estados";
import { BarraIndice } from "~/components/graficos";
import { ExportarCsv, Tabela, type Coluna } from "~/components/tabela";
import { ComoCalculamos, Secao, TituloPagina, ValorIndicador } from "~/components/ui";
import { FiltroRapido } from "~/components/filtros";
import { listarPartidos } from "~/server/partidos.server";
import { comCache } from "~/lib/cache-cliente";
import { indice, moedaCompacta, numero } from "~/lib/formato";
import { useReferencias } from "~/lib/use-referencias";
import type { Partido } from "~/types/partidos";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { anosDaLegislatura, FONTES } from "~/lib/citacao";

export async function loader({ request }: Route.LoaderArgs) {
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  return { partidos: await listarPartidos(request, legislatura) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("partidos", args);

/** Poucos itens: a ordenação é feita aqui mesmo, a partir da URL. */
const ORDENS: Record<string, (p: Partido) => number | string> = {
  sigla: (p) => p.sigla,
  bancada: (p) => p.bancada,
  coesao: (p) => p.coesaoMedia ?? -1,
  alinhamento: (p) => p.alinhamentoGoverno.percentual ?? -1,
  gastoMedio: (p) => p.gastoMedioPorDeputado ?? -1,
};

const colunas: Coluna<Partido>[] = [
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
  { titulo: "Bancada", ordenar: "bancada", alinhar: "direita", celula: (p) => numero(p.bancada), csv: (p) => p.bancada },
  {
    titulo: "Coesão média",
    ordenar: "coesao",
    alinhar: "direita",
    celula: (p) => <BarraIndice valor={p.coesaoMedia} texto={indice(p.coesaoMedia)} />,
    csv: (p) => p.coesaoMedia,
  },
  {
    titulo: "Alinhamento com o governo",
    ordenar: "alinhamento",
    alinhar: "direita",
    celula: (p) => <ValorIndicador indicador={p.alinhamentoGoverno} />,
    csv: (p) => p.alinhamentoGoverno.percentual,
  },
  {
    titulo: "Gasto médio por deputado",
    ordenar: "gastoMedio",
    alinhar: "direita",
    classe: "hidden lg:table-cell",
    celula: (p) => moedaCompacta(p.gastoMedioPorDeputado),
    csv: (p) => p.gastoMedioPorDeputado,
  },
];

export default function Partidos({ loaderData }: Route.ComponentProps) {
  const { partidos } = loaderData;
  const { legislaturas, legislaturaAtual } = useReferencias();
  const [busca] = useSearchParams();
  const campo = busca.get("ordenarPor") && ORDENS[busca.get("ordenarPor")!] ? busca.get("ordenarPor")! : "bancada";
  const ordem = busca.get("ordem") === "asc" || (!busca.get("ordem") && campo === "sigla") ? "asc" : "desc";
  const chave = ORDENS[campo];
  const ordenados = [...partidos].sort((a, b) => {
    const x = chave(a);
    const y = chave(b);
    const r = typeof x === "string" ? x.localeCompare(String(y)) : x - (y as number);
    return ordem === "asc" ? r : -r;
  });
  const legislatura = busca.get("legislatura") ?? String(legislaturaAtual);

  return (
    <>
      <MetaPagina titulo="Partidos" />
      <TituloPagina
        titulo="Partidos"
        descricao="Tamanho da bancada, quanto o partido vota unido, alinhamento com o governo e gasto médio da cota por deputado."
        acoes={
          <FiltroRapido
            nome="legislatura"
            rotulo="Legislatura"
            valor={String(legislatura)}
            opcoes={legislaturas.map((l) => ({ valor: String(l.id), texto: `${l.id}ª (${l.inicio.slice(0, 4)}–${l.fim?.slice(0, 4) ?? ""})` }))}
          />
        }
      />
      <Secao
        titulo={`${numero(partidos.length)} partidos com deputados na ${legislatura}ª legislatura`}
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Bancada: deputados no exercício do mandato (ao fim, nas legislaturas encerradas). Coesão <ComoCalculamos metrica="coesao" /> Alinhamento: orientações do partido
            iguais às do Governo <ComoCalculamos metrica="alinhamentoGoverno" />
          </span>
        }
        acoes={<ExportarCsv itens={ordenados} colunas={colunas} arquivo={`partidos-${legislatura}`} />}
      >
        {partidos.length === 0 ? (
          <Vazio titulo="Sem partidos nesta legislatura" sugestao={null} />
        ) : (
          <Tabela itens={ordenados} colunas={colunas} chave={(p) => p.id} ordenacao={{ campo, ordem }} legenda="Partidos" />
        )}
      </Secao>
      <ComoCitar titulo={`Partidos na ${legislatura}ª legislatura`} recursos={[...FONTES.partidos, ...FONTES.deputados, ...FONTES.votacoes, ...FONTES.despesas]} anos={anosDaLegislatura(legislaturas, Number(legislatura))} efetivos={{ legislatura }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
