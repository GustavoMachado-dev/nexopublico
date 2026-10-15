import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/frentes";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, CampoTexto, filtrosAtivos } from "~/components/filtros";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { Secao, TituloPagina } from "~/components/ui";
import { listarFrentes } from "~/server/frentes.server";
import { referencias } from "~/server/referencias.server";
import { numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Frente } from "~/types/frentes";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const [pagina, refs] = await Promise.all([
    listarFrentes(request, {
      legislatura: busca.get("legislatura"),
      busca: busca.get("busca"),
      pagina: busca.get("pagina"),
      itens: 30,
    }),
    referencias(request),
  ]);
  return { pagina, refs };
}

export const shouldRevalidate = seUrlMudou;

const colunas: Coluna<Frente>[] = [
  {
    titulo: "Frente",
    principal: true,
    celula: (f) => (
      <Link to={`/frentes/${f.id}`} className="link">
        {f.titulo}
      </Link>
    ),
    csv: (f) => f.titulo,
  },
  { titulo: "Coordenação", celula: (f) => f.coordenador ?? "—", csv: (f) => f.coordenador },
  { titulo: "Deputados", alinhar: "direita", celula: (f) => numero(f.membros), csv: (f) => f.membros },
];

export default function Frentes({ loaderData }: Route.ComponentProps) {
  const { pagina, refs } = loaderData;
  const [busca] = useSearchParams();
  const ativos = filtrosAtivos(busca, [
    { param: "busca", rotulo: "Busca" },
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
  ]);

  return (
    <>
      <title>Frentes parlamentares — NexoPúblico</title>
      <TituloPagina
        titulo="Frentes parlamentares"
        descricao="Grupos de deputados (e senadores) organizados em torno de um tema ou setor. Cada deputado pode participar de várias frentes."
        acoes={
          <Link to="/analises/frentes" className="botao">
            Sobreposição entre frentes
          </Link>
        }
      />
      <BarraFiltros ativos={ativos}>
        <CampoTexto nome="busca" rotulo="Título" valor={busca.get("busca")} placeholder="Ex.: saúde" className="sm:col-span-2" />
        <CampoSelecao
          nome="legislatura"
          rotulo="Legislatura"
          valor={busca.get("legislatura")}
          todos="Atual"
          opcoes={refs.legislaturas.map((l) => ({ valor: String(l.id), texto: `${l.id}ª` }))}
        />
      </BarraFiltros>
      <Secao
        titulo={<Contagem total={pagina.total} singular="frente" plural="frentes" />}
        acoes={<ExportarCsv itens={pagina.itens} colunas={colunas} arquivo="frentes" />}
      >
        {pagina.itens.length === 0 ? <Vazio /> : <Tabela itens={pagina.itens} colunas={colunas} chave={(f) => f.id} legenda="Frentes" />}
        <Paginacao pagina={pagina} />
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
