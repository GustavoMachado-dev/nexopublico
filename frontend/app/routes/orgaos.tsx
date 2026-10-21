import { Link } from "react-router";
import type { Route } from "./+types/orgaos";
import { BarraFiltros, CampoMarcar, CampoTexto, type DefinicaoFiltro } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { TituloPagina } from "~/components/ui";
import { listarOrgaos } from "~/server/orgaos.server";
import { comCache } from "~/lib/cache-cliente";
import { numero } from "~/lib/formato";
import type { Orgao } from "~/types/orgaos";
import { MetaPagina } from "~/components/compartilhamento";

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

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("orgaos", args);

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
  const filtros: DefinicaoFiltro[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "ativos", rotulo: "Situação", texto: (v) => (v === "false" ? "incluindo encerrados" : "só em funcionamento") },
  ];

  return (
    <>
      <MetaPagina titulo="Comissões e órgãos" />
      <TituloPagina
        titulo="Comissões e órgãos"
        descricao="Comissões permanentes e especiais, CPIs, a Mesa e outros órgãos da Câmara. Por padrão, só os em funcionamento e com membros."
        voltar={{ href: "/agenda", texto: "Agenda" }}
      />
      <BarraFiltros filtros={filtros}>
        <CampoTexto nome="busca" rotulo="Sigla ou nome" placeholder="Ex.: CCJC ou saúde" className="sm:col-span-2" />
        <CampoMarcar nome="ativos" valor="false" rotulo="Incluir encerrados" />
      </BarraFiltros>
      <SecaoListagem pagina={pagina} colunas={colunas} chave={(o) => o.id} legenda="Órgãos" contagem={["órgão", "órgãos"]} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
