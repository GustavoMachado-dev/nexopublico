import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/orgaos";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, CampoTexto, filtrosAtivos } from "~/components/filtros";
import { Contagem, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { Secao, TituloPagina } from "~/components/ui";
import { listarOrgaos } from "~/server/orgaos.server";
import { numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Orgao } from "~/types/orgaos";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const pagina = await listarOrgaos(request, {
    busca: busca.get("busca"),
    ativos: busca.get("ativos"),
    pagina: busca.get("pagina"),
    itens: 30,
  });
  return { pagina };
}

export const shouldRevalidate = seUrlMudou;

const colunas: Coluna<Orgao>[] = [
  {
    titulo: "Órgão",
    principal: true,
    celula: (o) => (
      <div className="max-w-2xl">
        <Link to={`/orgaos/${o.id}`} className="link">
          {o.sigla}
        </Link>
        <p className="suave line-clamp-2 text-xs">{o.nome}</p>
      </div>
    ),
  },
  { titulo: "Tipo", celula: (o) => o.tipo ?? "—" },
  { titulo: "Situação", celula: (o) => o.situacao ?? "—", classe: "hidden lg:table-cell" },
  { titulo: "Membros", alinhar: "direita", celula: (o) => numero(o.membrosAtuais) },
];

export default function Orgaos({ loaderData }: Route.ComponentProps) {
  const { pagina } = loaderData;
  const [busca] = useSearchParams();
  const ativos = filtrosAtivos(busca, [
    { param: "busca", rotulo: "Busca" },
    { param: "ativos", rotulo: "Situação", texto: (v) => (v === "false" ? "incluindo encerrados" : "só em funcionamento") },
  ]);

  return (
    <>
      <title>Comissões e órgãos — NexoPúblico</title>
      <TituloPagina
        titulo="Comissões e órgãos"
        descricao="Comissões permanentes e especiais, CPIs, a Mesa e outros órgãos da Câmara. Por padrão, só os em funcionamento e com membros."
        voltar={{ href: "/agenda", texto: "Agenda" }}
      />
      <BarraFiltros ativos={ativos}>
        <CampoTexto nome="busca" rotulo="Sigla ou nome" valor={busca.get("busca")} placeholder="Ex.: CCJC ou saúde" className="sm:col-span-2" />
        <CampoSelecao
          nome="ativos"
          rotulo="Situação"
          valor={busca.get("ativos")}
          todos="Em funcionamento"
          opcoes={[{ valor: "false", texto: "Todos, incluindo encerrados" }]}
        />
      </BarraFiltros>
      <Secao titulo={<Contagem total={pagina.total} singular="órgão" plural="órgãos" />}>
        {pagina.itens.length === 0 ? <Vazio /> : <Tabela itens={pagina.itens} colunas={colunas} chave={(o) => o.id} legenda="Órgãos" />}
        <Paginacao pagina={pagina} />
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
