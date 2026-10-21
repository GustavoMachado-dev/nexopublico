import { Link } from "react-router";
import type { Route } from "./+types/fornecedores";
import { BarraFiltros, CampoSelecao, CampoTexto, type DefinicaoFiltro, opcoesAnos, rotuloDe } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { TituloPagina } from "~/components/ui";
import { listarFornecedores } from "~/server/gastos.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { categoria, cnpjCpf, moeda, numero } from "~/lib/formato";
import type { Fornecedor } from "~/types/gastos";
import { inteiro } from "~/lib/url";
import { useReferencias } from "~/lib/use-referencias";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  // Com o ano na URL, a consulta sai sem esperar o ano padrão.
  const ano = inteiro(busca.get("ano")) ?? (await anoMaisRecente("despesas"));
  const [pagina, anos] = await Promise.all([
    listarFornecedores(request, {
      ano,
      busca: busca.get("busca"),
      categoria: busca.get("categoria"),
      pagina: busca.get("pagina"),
      itens: 30,
    }),
    anosDisponiveis("despesas"),
  ]);
  return { pagina, ano, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("fornecedores", args);

export default function Fornecedores({ loaderData }: Route.ComponentProps) {
  const { pagina, ano, anos } = loaderData;
  const refs = useReferencias();
  const opcoesCategoria = refs.categoriasDespesa.map((c) => ({ valor: c.id, texto: categoria(c.nome) }));
  const filtros: DefinicaoFiltro[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "categoria", rotulo: "Categoria", texto: (v) => rotuloDe(opcoesCategoria, v) },
  ];

  const colunas: Coluna<Fornecedor>[] = [
    {
      titulo: "Fornecedor",
      principal: true,
      celula: (f) => (
        <Link to={`/fornecedores/${f.id}?ano=${ano}`} className="link">
          {f.nome}
        </Link>
      ),
      csv: (f) => f.nome,
    },
    { titulo: "CNPJ/CPF", celula: (f) => <span className="tabular-nums">{cnpjCpf(f.cnpjCpf)}</span>, csv: (f) => f.cnpjCpf },
    { titulo: "Total recebido", alinhar: "direita", celula: (f) => moeda(f.total), csv: (f) => f.total },
    { titulo: "Lançamentos", alinhar: "direita", celula: (f) => numero(f.lancamentos), csv: (f) => f.lancamentos },
    { titulo: "Deputados", alinhar: "direita", celula: (f) => numero(f.deputados), csv: (f) => f.deputados },
  ];

  return (
    <>
      <MetaPagina titulo={`Fornecedores da cota em ${ano}`} />
      <TituloPagina
        titulo="Fornecedores da cota parlamentar"
        descricao="Empresas e pessoas que receberam pagamentos da cota, do maior para o menor valor no ano."
        voltar={{ href: "/gastos", texto: "Gastos" }}
      />
      <BarraFiltros filtros={filtros}>
        <CampoTexto nome="busca" rotulo="Nome ou CNPJ/CPF" placeholder="Ex.: posto ou 02012862" className="sm:col-span-2" />
        <CampoSelecao nome="ano" rotulo="Ano" valor={String(ano)} todos={null} opcoes={opcoesAnos(anos)} colunas={4} />
        <CampoSelecao nome="categoria" rotulo="Categoria" todos="Todas" opcoes={opcoesCategoria} className="sm:col-span-2" />
      </BarraFiltros>

      <SecaoListagem
        pagina={pagina}
        colunas={colunas}
        chave={(f) => f.id}
        legenda="Fornecedores"
        contagem={["fornecedor", "fornecedores"]}
        csv={`fornecedores-${ano}`}
      />
      <ComoCitar titulo={`Fornecedores da cota em ${ano}`} recursos={FONTES.despesas} anos={[ano]} efetivos={{ ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
