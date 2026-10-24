import type { ReactNode } from "react";
import { Link, useNavigate } from "react-router";
import type { Route } from "./+types/comparar";
import { Avatar } from "~/components/deputado";
import { IconeFechar } from "~/components/icones";
import { SeletorDeputado } from "~/components/seletor-deputado";
import { ComoCalculamos, CopiarLink, Secao, TituloPagina, ValorIndicador } from "~/components/ui";
import { buscarDistribuicao, compararDeputados } from "~/server/deputados.server";
import { fracaoAbaixo } from "~/lib/estatistica";
import { anoMaisRecente } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { categoria, moedaCompacta, nomeDeputado, numero, percentual } from "~/lib/formato";
import type { ChaveMetrica } from "~/lib/metricas";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Distribuicao, GastosComparados, Perfil } from "~/types/deputados";
import { inteiro } from "~/lib/url";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

const MAXIMO = 4;
/** Cores das séries (uma por deputado, nunca de partido). */
const SERIES = ["bg-serie-1", "bg-serie-2", "bg-serie-3", "bg-serie-4"];

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const ids = [...new Set(busca.getAll("ids").map(inteiro).filter((i): i is number => i !== undefined))].slice(0, MAXIMO);
  if (ids.length < 2) return { ids, comparacao: null, distribuicao: null };

  const ano = await anoMaisRecente("despesas");
  const comparacao = await compararDeputados(request, ids, busca.get("legislatura"), ano);
  // Para a posição de cada deputado entre todos da legislatura; sem ela, só os valores.
  const distribuicao = await buscarDistribuicao(comparacao.legislatura).catch(() => null);
  return { ids, comparacao, distribuicao };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("comparar", args);

type Linha = {
  rotulo: string;
  metrica?: ChaveMetrica;
  valor: (p: Perfil) => number | null;
  texto: (p: Perfil) => ReactNode;
  /** Valores de todos os deputados da legislatura, para a posição de cada um. */
  distribuicao?: (d: Distribuicao) => number[];
  /** Mediana da Câmara, formatada (a mesma para todos os comparados). */
  mediana?: (p: Perfil) => string | null;
};

const pct = (v: number | null) => (v == null ? null : percentual(v));

const LINHAS: Linha[] = [
  {
    rotulo: "Gasto da cota (legislatura)",
    metrica: "gasto",
    valor: (p) => p.metricas.gasto,
    texto: (p) => moedaCompacta(p.metricas.gasto),
    distribuicao: (d) => d.gasto,
    mediana: (p) => (p.comparacao.camara.gasto == null ? null : moedaCompacta(p.comparacao.camara.gasto)),
  },
  {
    rotulo: "Presença em votações",
    metrica: "presencaVotacoes",
    valor: (p) => p.metricas.presencaVotacoes.percentual,
    texto: (p) => <ValorIndicador indicador={p.metricas.presencaVotacoes} />,
    distribuicao: (d) => d.presencaVotacoes,
    mediana: (p) => pct(p.comparacao.camara.presencaVotacoes),
  },
  {
    rotulo: "Fidelidade partidária",
    metrica: "fidelidadePartidaria",
    valor: (p) => p.metricas.fidelidadePartidaria.percentual,
    texto: (p) => <ValorIndicador indicador={p.metricas.fidelidadePartidaria} />,
    distribuicao: (d) => d.fidelidadePartidaria,
    mediana: (p) => pct(p.comparacao.camara.fidelidadePartidaria),
  },
  {
    rotulo: "Alinhamento com o governo",
    metrica: "alinhamentoGoverno",
    valor: (p) => p.metricas.alinhamentoGoverno.percentual,
    texto: (p) => <ValorIndicador indicador={p.metricas.alinhamentoGoverno} />,
    distribuicao: (d) => d.alinhamentoGoverno,
    mediana: (p) => pct(p.comparacao.camara.alinhamentoGoverno),
  },
  {
    rotulo: "Presença em reuniões",
    metrica: "presencaReunioes",
    valor: (p) => p.metricas.presencaReunioes.percentual,
    texto: (p) => <ValorIndicador indicador={p.metricas.presencaReunioes} />,
    distribuicao: (d) => d.presencaReunioes,
    mediana: (p) => pct(p.comparacao.camara.presencaReunioes),
  },
  {
    rotulo: "Proposições apresentadas",
    metrica: "proposicoesApresentadas",
    valor: (p) => p.metricas.proposicoesApresentadas,
    texto: (p) => numero(p.metricas.proposicoesApresentadas),
    distribuicao: (d) => d.proposicoesApresentadas,
    mediana: (p) => (p.comparacao.camara.proposicoesApresentadas == null ? null : numero(p.comparacao.camara.proposicoesApresentadas)),
  },
  {
    rotulo: "Viraram lei",
    metrica: "transformacaoLei",
    valor: (p) => p.metricas.proposicoesTransformadas,
    texto: (p) => numero(p.metricas.proposicoesTransformadas),
  },
  { rotulo: "Frentes parlamentares", valor: (p) => p.frentes, texto: (p) => numero(p.frentes) },
  { rotulo: "Comissões atuais", valor: (p) => p.comissoesAtuais, texto: (p) => numero(p.comissoesAtuais) },
];

export default function Comparar({ loaderData }: Route.ComponentProps) {
  const { ids, comparacao, distribuicao } = loaderData;
  const linkCom = useLinkComParametros();
  const navigate = useNavigate();
  const adicionar = (id: number) => navigate(linkCom({ ids: [...ids, id] }), { preventScrollReset: true });
  const remover = (id: number) => linkCom({ ids: ids.filter((i) => i !== id) });

  // Na ordem da URL (a API pode devolver em outra ordem).
  const deputados = comparacao
    ? ids.map((id) => comparacao.deputados.find((d) => d.id === id)).filter((d): d is Perfil => d != null)
    : [];

  return (
    <>
      <MetaPagina titulo="Comparar deputados" />
      <TituloPagina
        titulo="Comparar deputados"
        descricao="Escolha de 2 a 4 deputados para ver métricas lado a lado, gastos por categoria e quanto votaram igual."
        voltar={{ href: "/deputados", texto: "Deputados" }}
        acoes={ids.length >= 2 ? <CopiarLink texto="Copiar link da comparação" /> : undefined}
      />

      <div className="mb-6 flex flex-wrap items-end gap-4">
        {ids.length < MAXIMO && <SeletorDeputado aoEscolher={adicionar} excluir={ids} />}
        {ids.length < 2 && (
          <p className="suave text-sm">
            {ids.length === 0 ? "Escolha o primeiro deputado." : "Escolha mais um deputado para comparar."}
          </p>
        )}
      </div>

      {comparacao && deputados.length >= 2 && (
        <div className="space-y-6">
          <Secao titulo="Métricas lado a lado" descricao={`${comparacao.legislatura}ª legislatura.`}>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[36rem] text-sm">
                <thead>
                  <tr>
                    <th className="w-56" />
                    {deputados.map((d, i) => (
                      <th key={d.id} scope="col" className="px-3 pb-3 text-left align-bottom font-normal">
                        <div className="flex items-start gap-2">
                          <Avatar nome={d.nome} urlFoto={d.urlFoto} tamanho="p" />
                          <div className="min-w-0">
                            <Link to={`/deputados/${d.id}`} className="link block">
                              {d.nome}
                            </Link>
                            <span className="suave text-xs">
                              {d.mandatoAtual?.partido}-{d.mandatoAtual?.uf}
                            </span>
                            <span className={`ml-2 inline-block size-2.5 rounded-sm ${SERIES[i]}`} aria-hidden="true" />
                          </div>
                          <Link to={remover(d.id)} preventScrollReset className="suave ml-auto rounded p-0.5 hover:bg-slate-100 dark:hover:bg-slate-800" title="Remover da comparação">
                            <IconeFechar className="size-3.5" />
                            <span className="sr-only">Remover {d.nome}</span>
                          </Link>
                        </div>
                      </th>
                    ))}
                    <th scope="col" className="suave px-3 pb-3 text-left align-bottom text-xs font-medium">
                      Mediana da Câmara
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {LINHAS.map((l) => {
                    const todos = distribuicao && l.distribuicao ? l.distribuicao(distribuicao) : null;
                    return (
                      <tr key={l.rotulo} className="border-t border-slate-200 dark:border-slate-700">
                        <th scope="row" className="py-2.5 pr-3 text-left font-medium">
                          <span className="inline-flex items-center gap-1">
                            {l.rotulo} {l.metrica && <ComoCalculamos metrica={l.metrica} />}
                          </span>
                        </th>
                        {deputados.map((d) => {
                          const v = l.valor(d);
                          return (
                            <td key={d.id} className="px-3 py-2.5 tabular-nums">
                              <span className="font-medium">{l.texto(d)}</span>
                              {todos && todos.length > 0 && v != null && (
                                <span className="suave block text-xs">maior que {percentual(fracaoAbaixo(todos, v) * 100, 0)} dos deputados</span>
                              )}
                            </td>
                          );
                        })}
                        <td className="suave px-3 py-2.5 tabular-nums">{l.mediana?.(deputados[0]) ?? "—"}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <p className="suave mt-3 text-xs">
              Abaixo de cada valor, a posição entre os deputados da legislatura (a mesma base da mediana da Câmara):
              diferenças pequenas entre os comparados podem não mudar quase nada nessa posição.
            </p>
          </Secao>

          <Secao
            titulo="Quanto votaram igual"
            descricao={
              <span className="inline-flex items-center gap-1">
                Votações nominais do Plenário em que os dois votaram Sim ou Não. <ComoCalculamos metrica="proximidade" />
              </span>
            }
          >
            <ul className="grid gap-3 sm:grid-cols-2">
              {comparacao.concordancia.map((c) => {
                const a = deputados.find((d) => d.id === c.deputadoA);
                const b = deputados.find((d) => d.id === c.deputadoB);
                return (
                  <li key={`${c.deputadoA}-${c.deputadoB}`} className="rounded-lg border border-slate-200 p-3 dark:border-slate-700">
                    <div className="text-sm">
                      {a ? nomeDeputado(a) : c.deputadoA} e {b ? nomeDeputado(b) : c.deputadoB}
                    </div>
                    {c.concordancia != null ? (
                      <>
                        <div className="mt-1 flex items-baseline gap-2">
                          <span className="text-2xl font-semibold tabular-nums">{percentual(c.concordancia)}</span>
                          <span className="suave text-xs">
                            votaram igual em {numero(Math.round((c.concordancia / 100) * c.votacoesEmComum))} de {numero(c.votacoesEmComum)}{" "}
                            votações em comum
                          </span>
                        </div>
                        <div className="mt-2 h-2 rounded-full bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                          <div className="h-full rounded-full bg-destaque-500" style={{ width: `${c.concordancia}%` }} />
                        </div>
                      </>
                    ) : (
                      <p className="suave mt-1 text-sm">Sem votações em comum no período.</p>
                    )}
                  </li>
                );
              })}
            </ul>
          </Secao>

          {comparacao.ano && <GastosAgrupados deputados={deputados} gastos={comparacao.gastos} ano={comparacao.ano} />}
        </div>
      )}
      {comparacao && (
        <ComoCitar
          titulo="Comparação de deputados"
          recursos={[...FONTES.deputados, ...FONTES.despesas, ...FONTES.votacoes]}
          anos={comparacao.ano != null ? [comparacao.ano] : undefined}
          efetivos={{ legislatura: comparacao.legislatura, ano: comparacao.ano }}
        />
      )}
    </>
  );
}

/** Barras agrupadas por categoria: uma barra por deputado, nas maiores categorias somadas. */
function GastosAgrupados({ deputados, gastos, ano }: { deputados: Perfil[]; gastos: GastosComparados[]; ano: number }) {
  const porDeputado = new Map(gastos.map((g) => [g.deputadoId, g]));
  const totalDe = (id: number) => porDeputado.get(id)?.porCategoria.reduce((soma, c) => soma + c.total, 0) ?? 0;
  const totais = new Map<number, { nome: string; total: number }>();
  for (const g of gastos) {
    for (const c of g.porCategoria) {
      const atual = totais.get(c.id) ?? { nome: c.nome, total: 0 };
      atual.total += c.total;
      totais.set(c.id, atual);
    }
  }
  const categorias = [...totais.entries()].sort((a, b) => b[1].total - a[1].total).slice(0, 6);
  const maximo = Math.max(...gastos.flatMap((g) => g.porCategoria.map((c) => c.total)), 1);

  return (
    <Secao
      titulo={`Gastos por categoria em ${ano}`}
      descricao="As seis categorias com mais gasto somando os deputados comparados. Ao lado de cada valor, a parte que a categoria representa no gasto total do deputado."
    >
      <div className="mb-4 flex flex-wrap gap-x-4 gap-y-1 text-xs">
        {deputados.map((d, i) => (
          <span key={d.id} className="flex items-center gap-1.5">
            <span className={`inline-block size-2.5 rounded-sm ${SERIES[i]}`} aria-hidden="true" />
            {d.nome}: <span className="font-medium tabular-nums">{moedaCompacta(totalDe(d.id))}</span>
          </span>
        ))}
      </div>
      {categorias.length === 0 ? (
        <p className="suave text-sm">Nenhum gasto em {ano}.</p>
      ) : (
        <ul className="space-y-4">
          {categorias.map(([id, c]) => (
            <li key={id}>
              <div className="mb-1 text-sm font-medium">{categoria(c.nome)}</div>
              <div className="space-y-1">
                {deputados.map((d, i) => {
                  const valor = porDeputado.get(d.id)?.porCategoria.find((x) => x.id === id)?.total ?? 0;
                  return (
                    <div key={d.id} className="flex items-center gap-2">
                      <div className="h-3 flex-1 rounded-sm bg-slate-100 dark:bg-slate-800">
                        <div className={`h-full rounded-sm ${SERIES[i]}`} style={{ width: `${(valor / maximo) * 100}%` }} />
                      </div>
                      <span className="w-40 shrink-0 text-right text-xs whitespace-nowrap tabular-nums">
                        <span className="sr-only">{d.nome}: </span>
                        <span className="font-medium">{moedaCompacta(valor)}</span>
                        {totalDe(d.id) > 0 && <span className="suave"> · {percentual((valor / totalDe(d.id)) * 100, 0)}</span>}
                      </span>
                    </div>
                  );
                })}
              </div>
            </li>
          ))}
        </ul>
      )}
    </Secao>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
