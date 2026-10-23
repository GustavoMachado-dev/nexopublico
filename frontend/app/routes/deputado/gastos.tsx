import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/gastos";
import { Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, type DefinicaoFiltro, opcoesAnos } from "~/components/filtros";
import { BarrasHorizontais, ColunasMensais } from "~/components/graficos";
import { IconeDocumento } from "~/components/icones";
import { ExportarCsv, TabelaPaginada, type Coluna } from "~/components/tabela";
import { CartaoMetrica, ComoCalculamos, Ressalva, Secao, Selo } from "~/components/ui";
import { buscarGastosDeputado } from "~/server/deputados.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { categoria, cnpjCpf, data, MESES_COMPLETOS, moeda, moedaCompacta, numero, percentual } from "~/lib/formato";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Lancamento } from "~/types/deputados";
import { idDaRota, inteiro, linkExterno } from "~/lib/url";
import { FONTES } from "~/lib/citacao";
import { ComoCitarDeputado } from "~/components/deputado";
import { Incorporar } from "~/components/incorporar";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const busca = new URL(request.url).searchParams;
  // Com o ano na URL, a consulta sai sem esperar o ano padrão.
  const ano = inteiro(busca.get("ano")) ?? (await anoMaisRecente("despesas"));
  const [gastos, anos] = await Promise.all([
    buscarGastosDeputado(request, id, {
      ano,
      mes: busca.get("mes"),
      categoria: busca.get("categoria"),
      pagina: busca.get("pagina"),
      itens: 25,
    }),
    anosDisponiveis("despesas"),
  ]);
  return { gastos, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputado/gastos", args);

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
      linkExterno(l.urlDocumento) ? (
        <a href={linkExterno(l.urlDocumento)} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1 text-xs">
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
  const filtros: DefinicaoFiltro[] = [
    { param: "mes", rotulo: "Mês", texto: (v) => MESES_COMPLETOS[Number(v) - 1] ?? v },
    { param: "categoria", rotulo: "Categoria", texto: () => (nomeCategoria ? categoria(nomeCategoria) : "selecionada") },
  ];

  return (
    // Filtros 3 + resultados 9 (os três números em 3 + 3 + 3).
    <div className="grade-12">
      <div className="col-span-12 xl:col-span-3">
        <div className="xl:sticky xl:top-20">
          <BarraFiltros filtros={filtros} manter={["legislatura", "categoria"]} vertical>
        <CampoSelecao
          nome="ano"
          rotulo="Ano"
          valor={String(g.periodo.ano)}
          todos={null}
          opcoes={opcoesAnos(anos)}
          colunas={4}
        />
            <CampoSelecao nome="mes" rotulo="Mês" todos="Ano inteiro" opcoes={opcoesMes} />
          </BarraFiltros>
        </div>
      </div>

      <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
        <div className="grid gap-6 sm:grid-cols-3">
          <CartaoMetrica
            rotulo={`Total em ${periodo}`}
            valor={moedaCompacta(g.resumo.totalLiquido)}
            detalhe={`${moeda(g.resumo.totalLiquido)} · ${numero(g.resumo.lancamentos)} lançamentos`}
            metrica="gasto"
            periodo={periodo}
          />
          <CartaoMetrica
            rotulo="Mediana da Câmara"
            valor={g.resumo.medianaCamaraAnual != null ? moedaCompacta(g.resumo.medianaCamaraAnual) : "—"}
            detalhe={
              g.periodo.mes
                ? "Sem comparação no filtro de mês"
                : relacao != null
                  ? `Em ${g.periodo.ano}; o deputado gastou ${percentual(relacao, 0)} dela`
                  : undefined
            }
          />
          <CartaoMetrica
            rotulo="Maior categoria"
            valor={<span className="block text-base leading-snug">{maior ? categoria(maior.nome) : "—"}</span>}
            detalhe={
              maior && g.resumo.totalLiquido > 0
                ? `${moeda(maior.total)} · ${percentual((maior.total / g.resumo.totalLiquido) * 100, 0)} do total`
                : undefined
            }
          />
        </div>

        {g.porMes.some((m) => m.total > 0) && (
          <Secao titulo={`Gasto por mês em ${g.periodo.ano}`} descricao={<ResumoMeses porMes={g.porMes} />}>
            <ColunasMensais
              serie={g.porMes}
              formatar={moeda}
              formatarEixo={moedaCompacta}
              formatarCurto={(v) => `${numero(Math.round(v / 1000))} mil`}
              mesDestacado={g.periodo.mes}
              hrefMes={(mes) => linkCom({ mes: g.periodo.mes === mes ? null : mes })}
            />
          </Secao>
        )}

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
              <Incorporar
                caminho={`/incorporar/deputados/${g.deputado.id}/gastos`}
                efetivos={{ ano: g.periodo.ano }}
                titulo={`${g.deputado.nome}: gastos da cota por categoria em ${g.periodo.ano}`}
                altura={180 + 34 * g.porCategoria.length}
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
              <TabelaPaginada
                pagina={g.lancamentos}
                colunas={colunas}
                chave={(_, i) => i}
                destacar={(l) => l.acimaDoPadrao}
                legenda="Lançamentos da cota"
              />
              <Ressalva className="mt-3">
                Valores líquidos (documento menos glosa). Cada lançamento leva ao documento fiscal publicado pela Câmara.
              </Ressalva>
            </Secao>
          </>
        )}
        <ComoCitarDeputado assunto={`gastos da cota parlamentar em ${g.periodo.ano}`} recursos={FONTES.despesas} anos={[g.periodo.ano]} efetivos={{ ano: g.periodo.ano }} />
      </div>
    </div>
  );
}

/** Média dos meses com gasto e o maior mês, escritos acima do gráfico. */
function ResumoMeses({ porMes }: { porMes: { mes: number; total: number }[] }) {
  const comGasto = porMes.filter((m) => m.total > 0);
  const media = comGasto.reduce((s, m) => s + m.total, 0) / comGasto.length;
  const maior = comGasto.reduce((a, b) => (b.total > a.total ? b : a));
  return (
    <>
      Média dos {numero(comGasto.length)} meses com gasto: <span className="font-medium tabular-nums">{moeda(media)}</span>. Maior mês:{" "}
      {MESES_COMPLETOS[maior.mes - 1].toLowerCase()}, <span className="font-medium tabular-nums">{moeda(maior.total)}</span>. Clique num mês
      para ver só os lançamentos dele.
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
