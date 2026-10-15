import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputado.gastos";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, filtrosAtivos } from "~/components/filtros";
import { BarrasHorizontais } from "~/components/graficos";
import { IconeDocumento } from "~/components/icones";
import { ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, ComoCalculamos, Ressalva, Secao, Selo } from "~/components/ui";
import { buscarGastosDeputado } from "~/server/deputados.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { categoria, cnpjCpf, data, MESES_COMPLETOS, moeda, moedaCompacta, numero, percentual } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Lancamento } from "~/types/deputados";
import { idDaRota, inteiro } from "~/lib/url";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const busca = new URL(request.url).searchParams;
  const [anoPadrao, anos] = await Promise.all([anoMaisRecente(request, "despesas"), anosDisponiveis(request, "despesas")]);
  const ano = inteiro(busca.get("ano")) ?? anoPadrao;
  const gastos = await buscarGastosDeputado(request, id, {
    ano,
    mes: busca.get("mes"),
    categoria: busca.get("categoria"),
    pagina: busca.get("pagina"),
    itens: 25,
  });
  return { gastos, anos };
}

export const shouldRevalidate = seUrlMudou;

const colunas: Coluna<Lancamento>[] = [
  { titulo: "Data", celula: (l) => <span className="tabular-nums">{data(l.data)}</span>, csv: (l) => l.data },
  {
    titulo: "Fornecedor",
    principal: true,
    celula: (l) => (
      <div>
        <div className="font-medium">{l.fornecedor ?? "—"}</div>
        <div className="suave text-xs tabular-nums">{cnpjCpf(l.cnpjCpf)}</div>
      </div>
    ),
    csv: (l) => l.fornecedor,
  },
  { titulo: "CNPJ/CPF", celula: () => null, somenteCsv: true, csv: (l) => l.cnpjCpf },
  { titulo: "Categoria", celula: (l) => categoria(l.categoria), classe: "hidden lg:table-cell", csv: (l) => l.categoria },
  {
    titulo: "Valor",
    alinhar: "direita",
    celula: (l) => (
      <div>
        <div className="font-medium">{moeda(l.valorLiquido)}</div>
        {l.acimaDoPadrao && <Selo tom="aviso">acima do padrão</Selo>}
        {!!l.valorGlosa && l.valorGlosa > 0 && <div className="suave text-xs">glosa {moeda(l.valorGlosa)}</div>}
      </div>
    ),
    csv: (l) => l.valorLiquido,
  },
  { titulo: "Acima do padrão", celula: () => null, somenteCsv: true, csv: (l) => (l.acimaDoPadrao ? "sim" : "não") },
  {
    titulo: "Documento",
    celula: (l) =>
      l.urlDocumento ? (
        <a href={l.urlDocumento} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1 text-xs">
          <IconeDocumento className="size-3.5" /> {l.numDocumento ? `nº ${l.numDocumento}` : "ver nota"}
        </a>
      ) : (
        <span className="suave text-xs">{l.numDocumento ? `nº ${l.numDocumento}` : "—"}</span>
      ),
    csv: (l) => l.urlDocumento,
  },
];

export default function GastosDoDeputado({ loaderData }: Route.ComponentProps) {
  const { gastos: g, anos } = loaderData;
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
  const periodo = g.periodo.mes ? `${MESES_COMPLETOS[g.periodo.mes - 1]} de ${g.periodo.ano}` : String(g.periodo.ano);
  const categoriaAtual = inteiro(busca.get("categoria"));
  const nomeCategoria = g.porCategoria.find((c) => c.id === categoriaAtual)?.nome;
  const maior = g.porCategoria[0];
  const relacao = g.resumo.medianaCamaraAnual ? (g.resumo.totalLiquido / g.resumo.medianaCamaraAnual) * 100 : null;

  const opcoesMes = MESES_COMPLETOS.map((m, i) => ({ valor: String(i + 1), texto: m }));
  const ativos = filtrosAtivos(busca, [
    { param: "mes", rotulo: "Mês", texto: (v) => MESES_COMPLETOS[Number(v) - 1] ?? v },
    { param: "categoria", rotulo: "Categoria", texto: () => (nomeCategoria ? categoria(nomeCategoria) : "selecionada") },
  ]);

  return (
    <div className="space-y-5">
      <BarraFiltros ativos={ativos} manter={["legislatura", "categoria"]}>
        <CampoSelecao
          nome="ano"
          rotulo="Ano"
          valor={String(g.periodo.ano)}
          todos={null}
          opcoes={anos.map((a) => ({ valor: String(a), texto: String(a) }))}
        />
        <CampoSelecao nome="mes" rotulo="Mês" valor={busca.get("mes")} todos="Ano inteiro" opcoes={opcoesMes} />
      </BarraFiltros>

      <div className="grid gap-3 sm:grid-cols-3">
        <CartaoMetrica
          rotulo={`Total em ${periodo}`}
          valor={moeda(g.resumo.totalLiquido)}
          detalhe={`${numero(g.resumo.lancamentos)} lançamentos`}
          metrica="gasto"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo={`Mediana da Câmara em ${g.periodo.ano}`}
          valor={g.resumo.medianaCamaraAnual != null ? moedaCompacta(g.resumo.medianaCamaraAnual) : "—"}
          detalhe={
            g.periodo.mes
              ? "Sem comparação no filtro de mês"
              : relacao != null
                ? `O deputado gastou ${percentual(relacao, 0)} da mediana`
                : undefined
          }
        />
        <CartaoMetrica
          rotulo="Maior categoria"
          valor={<span className="text-lg">{maior ? categoria(maior.nome) : "—"}</span>}
          detalhe={
            maior && g.resumo.totalLiquido > 0
              ? `${moeda(maior.total)} · ${percentual((maior.total / g.resumo.totalLiquido) * 100, 0)} do total`
              : undefined
          }
        />
      </div>

      {g.porCategoria.length === 0 ? (
        <Secao>
          <Vazio titulo={`Sem lançamentos em ${periodo}`} sugestao="Escolha outro ano ou mês." />
        </Secao>
      ) : (
        <>
          <Secao titulo="Por categoria" descricao="Clique numa categoria para ver só os lançamentos dela.">
            <BarrasHorizontais
              rotuloLargo
              barras={g.porCategoria.map((c) => ({
                chave: c.id,
                rotulo: (
                  <Link
                    to={linkCom({ categoria: categoriaAtual === c.id ? null : c.id })}
                    preventScrollReset
                    className={`hover:underline ${categoriaAtual === c.id ? "font-semibold text-destaque-700 dark:text-destaque-300" : ""}`}
                  >
                    {categoria(c.nome)}
                  </Link>
                ),
                valor: c.total,
                texto: moeda(c.total),
              }))}
            />
          </Secao>

          <Secao
            titulo={nomeCategoria ? `Lançamentos — ${categoria(nomeCategoria)}` : "Lançamentos"}
            descricao={
              <span className="inline-flex items-center gap-1">
                Lançamentos marcados como “acima do padrão” têm valor incomum para a categoria; isso não indica
                irregularidade. <ComoCalculamos metrica="acimaDoPadrao" />
              </span>
            }
            acoes={
              <ExportarCsv itens={g.lancamentos.itens} colunas={colunas} arquivo={`gastos-${g.deputado.id}-${g.periodo.ano}`} />
            }
          >
            <Tabela
              itens={g.lancamentos.itens}
              colunas={colunas}
              chave={(_, i) => i}
              destacar={(l) => l.acimaDoPadrao}
              legenda="Lançamentos da cota"
            />
            <Paginacao pagina={g.lancamentos} />
            <Ressalva className="mt-3">
              Valores líquidos (documento menos glosa). Cada lançamento leva ao documento fiscal publicado pela Câmara.
            </Ressalva>
          </Secao>
        </>
      )}
    </div>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
