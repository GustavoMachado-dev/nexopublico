import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/outliers";
import { Vazio } from "~/components/estados";
import { Alternancia, BarraFiltros, CampoSegmentado, CampoSelecao, type DefinicaoFiltro, opcoesAnos } from "~/components/filtros";
import {
  criterioDaUrl,
  DistribuicaoCategorias,
  ehRegraDoSite,
  ExplicacaoCriterio,
  HistogramaCategoria,
  METODOS,
  nomeCategoria,
  textoParametro,
} from "~/components/outliers";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { ComoCalculamos, NumeroResumo, Ressalva, Secao } from "~/components/ui";
import { buscarOutliers, listarLancamentosIncomuns } from "~/server/analises.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { data, decimal, fracao, moeda, moedaCompacta, nomeDeputado, numero, partidoUf } from "~/lib/formato";
import { inteiro, linkExterno } from "~/lib/url";
import type { LancamentoIncomum, MetodoOutlier } from "~/types/analises";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const ano = inteiro(busca.get("ano")) ?? (await anoMaisRecente("despesas"));
  const criterio = criterioDaUrl(busca);
  const categoria = inteiro(busca.get("categoria")) ?? null;
  const parametros = { ano, categoria, ...criterio };
  const [lab, lancamentos, anos] = await Promise.all([
    buscarOutliers(request, parametros),
    listarLancamentosIncomuns(request, {
      ...parametros,
      ordem: busca.get("ordem"),
      pagina: busca.get("pagina"),
      itens: busca.get("itens"),
    }),
    anosDisponiveis("despesas"),
  ]);
  return { lab, lancamentos, anos, criterio };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("analises/outliers", args);

const ORDENS = [
  { valor: "razao", texto: "Mais acima do limite" },
  { valor: "valor", texto: "Maior valor" },
  { valor: "data", texto: "Mais recentes" },
];

export default function Outliers({ loaderData }: Route.ComponentProps) {
  const { lab, lancamentos, anos, criterio } = loaderData;
  const [busca] = useSearchParams();
  const categoria = lab.categorias.find((c) => c.id === lab.categoria) ?? null;
  const naoAvaliadas = lab.categorias.filter((c) => c.limite == null);
  const nomes = new Map(lab.categorias.map((c) => [String(c.id), nomeCategoria(c.nome)]));
  const metodo = METODOS[criterio.metodo];
  const filtros: DefinicaoFiltro[] = [
    { param: "categoria", rotulo: "Categoria", texto: (v) => nomes.get(v) ?? v },
    { param: "metodo", rotulo: "Método", texto: (v) => METODOS[v.toUpperCase() as MetodoOutlier]?.curto ?? v },
    { param: "parametro", rotulo: "Parâmetro" },
    { param: "escala", rotulo: "Escala", texto: (v) => (v.toUpperCase() === "LOG" ? "Logarítmica" : "Valor") },
  ];
  const ordem = ORDENS.find((o) => o.valor === busca.get("ordem"))?.valor ?? "razao";

  const colunas: Coluna<LancamentoIncomum>[] = [
    { titulo: "Data", celula: (l) => data(l.data), csv: (l) => l.data },
    {
      titulo: "Deputado",
      principal: true,
      celula: (l) => (
        <span>
          <Link to={`/deputados/${l.deputado.id}?ano=${lab.ano}`} className="link">
            {nomeDeputado(l.deputado)}
          </Link>{" "}
          <span className="suave text-xs">{partidoUf(l.deputado)}</span>
        </span>
      ),
      csv: (l) => nomeDeputado(l.deputado),
    },
    { titulo: "Categoria", celula: (l) => nomeCategoria(l.categoria), csv: (l) => l.categoria, classe: "max-w-56" },
    {
      titulo: "Fornecedor",
      celula: (l) =>
        l.fornecedorId ? (
          <Link to={`/fornecedores/${l.fornecedorId}?ano=${lab.ano}`} className="link">
            {l.fornecedor}
          </Link>
        ) : (
          (l.fornecedor ?? "—")
        ),
      csv: (l) => l.fornecedor,
      classe: "max-w-56",
    },
    { titulo: "Valor", alinhar: "direita", celula: (l) => <span className="font-medium">{moeda(l.valor)}</span>, csv: (l) => l.valor },
    { titulo: "Limite da categoria", alinhar: "direita", celula: (l) => moeda(l.limite), csv: (l) => l.limite },
    {
      titulo: "Vezes o limite",
      alinhar: "direita",
      celula: (l) => `${decimal(l.vezesLimite, 1)}×`,
      csv: (l) => l.vezesLimite,
    },
    {
      titulo: "Vezes a mediana",
      alinhar: "direita",
      celula: (l) => `${decimal(l.vezesMediana, 1)}×`,
      csv: (l) => l.vezesMediana,
      classe: "hidden xl:table-cell",
    },
    {
      titulo: "Documento",
      celula: (l) =>
        linkExterno(l.urlDocumento) ? (
          <a href={linkExterno(l.urlDocumento)} target="_blank" rel="noreferrer" className="link">
            {l.numDocumento || "Abrir"}
          </a>
        ) : (
          "—"
        ),
      csv: (l) => l.urlDocumento,
    },
  ];

  return (
    <div className="space-y-6">
      <MetaPagina titulo="Laboratório de valores incomuns" />
      <Secao
        titulo="Laboratório de valores incomuns na cota"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais lançamentos fogem do padrão da própria categoria de despesa, e quanto a resposta depende do método escolhido.
            <ComoCalculamos metrica="laboratorioOutliers" periodo={String(lab.ano)} />
          </span>
        }
      >
        <BarraFiltros filtros={filtros} manter={["ordem"]}>
          <CampoSelecao nome="ano" rotulo="Ano" valor={String(lab.ano)} todos={null} opcoes={opcoesAnos(anos)} colunas={4} />
          <CampoSelecao
            nome="categoria"
            rotulo="Categoria"
            todos="Todas"
            opcoes={lab.categorias.map((c) => ({ valor: String(c.id), texto: nomeCategoria(c.nome) }))}
          />
          <CampoSegmentado
            nome="metodo"
            rotulo="Método"
            valor={criterio.metodo}
            todos={null}
            opcoes={(Object.keys(METODOS) as MetodoOutlier[]).map((m) => ({ valor: m, texto: METODOS[m].curto }))}
          />
          <CampoSelecao
            nome="parametro"
            rotulo={metodo.rotuloParametro[0].toUpperCase() + metodo.rotuloParametro.slice(1)}
            valor={String(criterio.parametro)}
            todos={null}
            opcoes={metodo.parametros.map((p) => ({
              valor: String(p),
              texto: `${textoParametro(criterio.metodo, p)}${p === metodo.padrao ? " (padrão)" : ""}`,
            }))}
          />
          <CampoSegmentado
            nome="escala"
            rotulo="Escala"
            valor={criterio.escala}
            todos={null}
            opcoes={[
              { valor: "VALOR", texto: "Valor" },
              { valor: "LOG", texto: "Logarítmica" },
            ]}
          />
        </BarraFiltros>

        <div className="grid gap-4 lg:grid-cols-[minmax(0,3fr)_minmax(0,2fr)]">
          <div>
            <h3 className="mb-1 text-sm font-semibold">
              Critério: {metodo.nome}, {metodo.rotuloParametro} {textoParametro(criterio.metodo, criterio.parametro)}
              {criterio.metodo !== "PERCENTIL" && `, escala ${criterio.escala === "LOG" ? "logarítmica" : "de valor"}`}
            </h3>
            <ExplicacaoCriterio criterio={criterio} />
            {ehRegraDoSite(criterio) && (
              <p className="mt-2 text-sm">É o mesmo critério do selo “acima do padrão” mostrado nos gastos dos deputados.</p>
            )}
          </div>
          <dl className="grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
            <NumeroResumo
              rotulo="Lançamentos avaliados"
              valor={numero(lab.avaliados)}
              detalhe={lab.avaliados < lab.lancamentos ? `de ${numero(lab.lancamentos)} no ano` : `em ${lab.ano}`}
            />
            <NumeroResumo
              rotulo="Incomuns"
              valor={numero(lab.acima)}
              detalhe={`${fracao(lab.avaliados ? lab.acima / lab.avaliados : null)} dos avaliados`}
            />
            <NumeroResumo rotulo="Valor somado dos incomuns" valor={moedaCompacta(lab.valorAcima)} detalhe={moeda(lab.valorAcima)} />
            <NumeroResumo
              rotulo="Categorias não avaliadas"
              valor={numero(naoAvaliadas.length)}
              detalhe={naoAvaliadas.length ? "menos de 30 lançamentos" : "todas têm amostra suficiente"}
            />
          </dl>
        </div>
        <Ressalva className="mt-4">
          Valor incomum não indica irregularidade: é só um valor raro para a categoria. Confira o documento fiscal antes de qualquer
          conclusão.
        </Ressalva>
      </Secao>

      {lab.categorias.length === 0 ? (
        <Vazio titulo={`Sem lançamentos da cota em ${lab.ano}`} sugestao="Escolha outro ano." />
      ) : (
        <>
          <Secao titulo="Distribuição por categoria" descricao="Do maior para o menor número de lançamentos incomuns.">
            <DistribuicaoCategorias lab={lab} />
          </Secao>

          {categoria && (
            <Secao
              titulo={`Histograma: ${nomeCategoria(categoria.nome)}`}
              descricao={
                categoria.limite == null
                  ? "Categoria não avaliada: menos de 30 lançamentos no ano."
                  : `${numero(categoria.acima)} de ${numero(categoria.lancamentos)} lançamentos acima de ${moeda(categoria.limite)}.`
              }
            >
              <dl className="mb-4 grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-5">
                <NumeroResumo rotulo="Mediana" valor={moeda(categoria.mediana)} />
                <NumeroResumo rotulo="Metade central" valor={`${moedaCompacta(categoria.q1)} a ${moedaCompacta(categoria.q3)}`} />
                <NumeroResumo rotulo="MAD (em reais)" valor={moeda(categoria.mad)} />
                <NumeroResumo rotulo="Maior lançamento" valor={moeda(categoria.maximo)} />
                <NumeroResumo
                  rotulo="Limite"
                  valor={categoria.limite == null ? "—" : moeda(categoria.limite)}
                  detalhe={categoria.observacao === "MAD_ZERO_USOU_P90" ? "MAD zero: usado o percentil 90" : undefined}
                />
              </dl>
              {lab.histograma.length > 0 && <HistogramaCategoria categoria={categoria} faixas={lab.histograma} />}
            </Secao>
          )}

          <SecaoListagem
            titulo={categoria ? `Lançamentos incomuns: ${nomeCategoria(categoria.nome)}` : "Lançamentos incomuns"}
            descricao="Cada lançamento comparado com o limite e a mediana da própria categoria."
            pagina={lancamentos}
            colunas={colunas}
            chave={(l, i) => `${l.deputado.id}-${l.numDocumento}-${l.data}-${i}`}
            legenda="Lançamentos incomuns"
            contagem={["lançamento", "lançamentos"]}
            csv={`incomuns-${lab.ano}`}
            acoes={
              <Alternancia
                rotulo="Ordenar"
                opcoes={ORDENS.map((o) => ({
                  chave: o.valor,
                  texto: o.texto,
                  mudancas: { ordem: o.valor === "razao" ? null : o.valor, pagina: null },
                  ativa: o.valor === ordem,
                }))}
              />
            }
            vazio={{ titulo: "Nenhum lançamento acima do limite", sugestao: "Experimente outro método ou um parâmetro menor." }}
          />

          <Secao titulo="Limitações">
            <ul className="suave list-disc space-y-1 pl-5 text-sm">
              <li>
                O grupo de comparação é a categoria no ano inteiro. Uma despesa legítima e rara (um evento, uma compra anual) aparece como
                incomum do mesmo jeito.
              </li>
              <li>
                O resultado muda bastante com o método e a escala: compare antes de concluir. Na escala de valor, categorias assimétricas
                (como manutenção de escritório e combustíveis) têm muitos lançamentos marcados só por estarem na cauda natural.
              </li>
              <li>Só a cauda de cima é avaliada; valores negativos (estornos) e lançamentos de lideranças ficam de fora.</li>
              <li>
                A Câmara publica lançamentos com atraso: o ano corrente está incompleto, e os limites dele mudam a cada carga.
              </li>
            </ul>
          </Secao>
        </>
      )}
      <ComoCitar titulo={`Valores incomuns na cota parlamentar em ${lab.ano}`} recursos={[...FONTES.deputados, ...FONTES.despesas]} anos={[lab.ano]} efetivos={{ ano: lab.ano }} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
