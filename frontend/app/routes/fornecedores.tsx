import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/fornecedores";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, CampoTexto, filtrosAtivos, rotuloDe } from "~/components/filtros";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { CopiarLink, Secao, TituloPagina } from "~/components/ui";
import { listarFornecedores } from "~/server/gastos.server";
import { anoMaisRecente, anosDisponiveis, referencias } from "~/server/referencias.server";
import { categoria, cnpjCpf, moeda, numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Fornecedor } from "~/types/gastos";
import { inteiro } from "~/lib/url";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const [anoPadrao, anos, refs] = await Promise.all([
    anoMaisRecente(request, "despesas"),
    anosDisponiveis(request, "despesas"),
    referencias(request),
  ]);
  const ano = inteiro(busca.get("ano")) ?? anoPadrao;
  const pagina = await listarFornecedores(request, {
    ano,
    busca: busca.get("busca"),
    categoria: busca.get("categoria"),
    pagina: busca.get("pagina"),
    itens: 30,
  });
  return { pagina, ano, anos, refs };
}

export const shouldRevalidate = seUrlMudou;

export default function Fornecedores({ loaderData }: Route.ComponentProps) {
  const { pagina, ano, anos, refs } = loaderData;
  const [busca] = useSearchParams();
  const opcoesCategoria = refs.categoriasDespesa.map((c) => ({ valor: c.id, texto: categoria(c.nome) }));
  const ativos = filtrosAtivos(busca, [
    { param: "busca", rotulo: "Busca" },
    { param: "categoria", rotulo: "Categoria", texto: (v) => rotuloDe(opcoesCategoria, v) },
  ]);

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
      <title>{`Fornecedores da cota em ${ano} — NexoPúblico`}</title>
      <TituloPagina
        titulo="Fornecedores da cota parlamentar"
        descricao="Empresas e pessoas que receberam pagamentos da cota, do maior para o menor valor no ano."
        voltar={{ href: "/gastos", texto: "Gastos" }}
        acoes={<CopiarLink />}
      />
      <BarraFiltros ativos={ativos}>
        <CampoTexto nome="busca" rotulo="Nome ou CNPJ/CPF" valor={busca.get("busca")} placeholder="Ex.: posto ou 02012862" className="sm:col-span-2" />
        <CampoSelecao nome="ano" rotulo="Ano" valor={String(ano)} todos={null} opcoes={anos.map((a) => ({ valor: String(a), texto: String(a) }))} />
        <CampoSelecao nome="categoria" rotulo="Categoria" valor={busca.get("categoria")} todos="Todas" opcoes={opcoesCategoria} className="sm:col-span-2" />
      </BarraFiltros>

      <Secao
        titulo={<Contagem total={pagina.total} singular="fornecedor" plural="fornecedores" />}
        acoes={<ExportarCsv itens={pagina.itens} colunas={colunas} arquivo={`fornecedores-${ano}`} />}
      >
        {pagina.itens.length === 0 ? <Vazio /> : <Tabela itens={pagina.itens} colunas={colunas} chave={(f) => f.id} legenda="Fornecedores" />}
        <Paginacao pagina={pagina} />
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
