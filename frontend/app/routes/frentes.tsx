import { Link } from "react-router";
import type { Route } from "./+types/frentes";
import { BarraFiltros, CampoSelecao, CampoTexto, type DefinicaoFiltro } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { TituloPagina } from "~/components/ui";
import { listarFrentes } from "~/server/frentes.server";
import { comCache } from "~/lib/cache-cliente";
import { numero } from "~/lib/formato";
import { useReferencias } from "~/lib/use-referencias";
import type { Frente } from "~/types/frentes";
import { MetaPagina } from "~/components/compartilhamento";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const pagina = await listarFrentes(request, {
    legislatura: busca.get("legislatura"),
    busca: busca.get("busca"),
    pagina: busca.get("pagina"),
    itens: 30,
  });
  return { pagina };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("frentes", args);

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
  const { pagina } = loaderData;
  const refs = useReferencias();
  const filtros: DefinicaoFiltro[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
  ];

  return (
    <>
      <MetaPagina titulo="Frentes parlamentares" />
      <TituloPagina
        titulo="Frentes parlamentares"
        descricao="Grupos de deputados (e senadores) organizados em torno de um tema ou setor. Cada deputado pode participar de várias frentes."
        acoes={
          <Link to="/analises/frentes" className="botao">
            Sobreposição entre frentes
          </Link>
        }
      />
      <BarraFiltros filtros={filtros}>
        <CampoTexto nome="busca" rotulo="Título" placeholder="Ex.: saúde" className="sm:col-span-2" />
        <CampoSelecao
          nome="legislatura"
          rotulo="Legislatura"
          todos="Atual"
          opcoes={refs.legislaturas.map((l) => ({ valor: String(l.id), texto: `${l.id}ª` }))}
        />
      </BarraFiltros>
      <SecaoListagem pagina={pagina} colunas={colunas} chave={(f) => f.id} legenda="Frentes" contagem={["frente", "frentes"]} csv="frentes" />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
