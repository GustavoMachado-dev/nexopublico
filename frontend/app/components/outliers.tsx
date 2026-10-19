import { Link } from "react-router";
import { Legenda } from "./graficos";
import { decimal, moeda, moedaCompacta, numero, percentual } from "~/lib/formato";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { CategoriaOutliers, EscalaOutlier, LaboratorioOutliers, MetodoOutlier } from "~/types/analises";

/*
 * Laboratório de outliers da cota. Os parâmetros aceitos espelham os do backend (listas fixas por método);
 * um parâmetro fora da lista na URL volta ao padrão do método em vez de virar erro.
 */

export const METODOS: Record<
  MetodoOutlier,
  { nome: string; curto: string; parametros: number[]; padrao: number; rotuloParametro: string }
> = {
  MAD: { nome: "Desvio absoluto mediano (z robusto)", curto: "MAD", parametros: [2.5, 3, 3.5, 5], padrao: 3.5, rotuloParametro: "z acima de" },
  IQR: { nome: "Intervalo interquartil (cerca de Tukey)", curto: "IQR", parametros: [1.5, 3], padrao: 1.5, rotuloParametro: "k" },
  PERCENTIL: { nome: "Percentil", curto: "Percentil", parametros: [95, 99, 99.5, 99.9], padrao: 99, rotuloParametro: "acima do percentil" },
};

export type Criterio = { metodo: MetodoOutlier; parametro: number; escala: EscalaOutlier };

/** Critério da URL, corrigido para uma combinação que a API aceita. Sem nada na URL: a regra do site. */
export function criterioDaUrl(busca: URLSearchParams): Criterio {
  const m = (busca.get("metodo") ?? "").toUpperCase();
  const metodo: MetodoOutlier = m in METODOS ? (m as MetodoOutlier) : "MAD";
  const p = Number(busca.get("parametro"));
  const parametro = METODOS[metodo].parametros.includes(p) ? p : METODOS[metodo].padrao;
  const escala: EscalaOutlier = busca.get("escala")?.toUpperCase() === "LOG" ? "LOG" : "VALOR";
  return { metodo, parametro, escala };
}

export const ehRegraDoSite = (c: Criterio) => c.metodo === "MAD" && c.parametro === 3.5 && c.escala === "VALOR";

export const textoParametro = (metodo: MetodoOutlier, p: number) =>
  metodo === "PERCENTIL" ? `${decimal(p, p % 1 ? 1 : 0)}º` : decimal(p, 1);

/** O que o critério escolhido significa, em uma frase com a fórmula. */
export function ExplicacaoCriterio({ criterio }: { criterio: Criterio }) {
  const k = textoParametro(criterio.metodo, criterio.parametro);
  const log = criterio.escala === "LOG";
  const x = log ? "log(valor)" : "valor";
  return (
    <div className="text-sm leading-relaxed">
      {criterio.metodo === "MAD" && (
        <p>
          Incomum quando <code className="text-xs">0,6745 × ({x} − mediana) ÷ MAD &gt; {k}</code>. O MAD é a mediana das distâncias até a
          mediana: como a mediana, não é puxado pelos próprios valores extremos. Com MAD zero (mais da metade dos lançamentos com o mesmo
          valor), vale o percentil 90.
        </p>
      )}
      {criterio.metodo === "IQR" && (
        <p>
          Incomum quando <code className="text-xs">{x} &gt; Q3 + {k} × (Q3 − Q1)</code>, em que Q1 e Q3 são os valores que deixam 25% e 75%
          dos lançamentos abaixo. {criterio.parametro === 3 ? "Com k = 3, só os extremos." : "Com k = 1,5, a cerca clássica de Tukey."}
        </p>
      )}
      {criterio.metodo === "PERCENTIL" && (
        <p>
          Incomum quando o valor passa do percentil {k} da categoria. Marca sempre cerca de {percentual(100 - criterio.parametro, 1)} dos
          lançamentos de cada categoria, haja ou não valores fora do comum: serve de referência, não de detector.
        </p>
      )}
      {criterio.metodo !== "PERCENTIL" && (
        <p className="suave mt-1">
          {log
            ? "Escala logarítmica: o método é aplicado ao logaritmo dos valores. Como valores em reais são assimétricos (muitos pequenos, poucos grandes), no log a cauda natural da distribuição deixa de parecer incomum."
            : "Escala de valor: o método é aplicado aos valores em reais. Em categorias muito assimétricas, a cauda natural da distribuição tende a ser marcada como incomum; compare com a escala logarítmica."}
        </p>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- distribuição por categoria

/** Eixo logarítmico em reais comum a todas as linhas, com marcas nas potências de 10. */
function eixoLog(min: number, max: number) {
  const a = Math.log10(Math.max(min, 0.01));
  const b = Math.log10(Math.max(max, min * 10));
  // Limitada às bordas: um limite acima do maior lançamento fica encostado na borda direita.
  const posicao = (v: number) => pct(Math.min(100, Math.max(0, ((Math.log10(Math.max(v, 0.01)) - a) / (b - a)) * 100)));
  const marcas: number[] = [];
  for (let e = Math.ceil(a); e <= Math.floor(b); e++) marcas.push(10 ** e);
  return { posicao, marcas };
}

const COR_CAIXA = "bg-destaque-200 border-destaque-500 dark:bg-destaque-900 dark:border-destaque-400";

/**
 * Uma linha por categoria, todas no mesmo eixo logarítmico: a linha fina vai do menor ao maior lançamento, a caixa
 * de Q1 a Q3, o traço na caixa é a mediana e a barra vertical é o limite de valor incomum.
 */
export function DistribuicaoCategorias({ lab }: { lab: LaboratorioOutliers }) {
  const linkCom = useLinkComParametros();
  const min = Math.min(...lab.categorias.map((c) => c.minimo).filter((v) => v > 0));
  const max = Math.max(...lab.categorias.map((c) => c.maximo));
  const { posicao, marcas } = eixoLog(min, max);

  return (
    <figure>
      <Legenda
        className="mb-3"
        itens={[
          { cor: "bg-slate-400 dark:bg-slate-500", rotulo: "Linha: do menor ao maior lançamento" },
          { cor: `border ${COR_CAIXA}`, rotulo: "Caixa: metade central (Q1 a Q3)" },
          { cor: "bg-slate-900 dark:bg-slate-100", rotulo: "Traço fino: mediana" },
          { cor: "bg-destaque-700 dark:bg-destaque-300", rotulo: "Barra grossa: limite (acima dele, incomum)" },
        ]}
      />
      <ol className="space-y-1.5">
        {lab.categorias.map((c) => {
          const ativa = lab.categoria === c.id;
          return (
            <li key={c.id}>
              <Link
                to={linkCom({ categoria: ativa ? null : c.id, pagina: null })}
                preventScrollReset
                className={`grid items-center gap-x-3 rounded-md px-1 py-1 text-sm hover:bg-slate-100 sm:grid-cols-[minmax(0,17rem)_1fr_8.5rem] dark:hover:bg-slate-800/60 ${ativa ? "bg-destaque-50 dark:bg-destaque-950/50" : ""}`}
                title={descricaoCategoria(c)}
                aria-current={ativa ? "true" : undefined}
              >
                <span className="truncate">{nomeCategoria(c.nome)}</span>
                <span className="relative h-5" aria-hidden="true">
                  <span
                    className="absolute top-1/2 h-px bg-slate-400 dark:bg-slate-500"
                    style={{ left: `${posicao(c.minimo)}%`, width: `${pct(posicao(c.maximo) - posicao(c.minimo))}%` }}
                  />
                  <span
                    className={`absolute top-1 bottom-1 rounded-sm border ${COR_CAIXA}`}
                    style={{ left: `${posicao(c.q1)}%`, width: `${pct(Math.max(0.4, posicao(c.q3) - posicao(c.q1)))}%` }}
                  />
                  <span className="absolute top-0.5 bottom-0.5 w-0.5 bg-slate-900 dark:bg-slate-100" style={{ left: `${posicao(c.mediana)}%` }} />
                  {c.limite != null && (
                    <span className="absolute top-0 bottom-0 w-1 rounded-sm bg-destaque-700 dark:bg-destaque-300" style={{ left: `${posicao(c.limite)}%` }} />
                  )}
                </span>
                <span className="text-right text-xs tabular-nums">
                  {c.limite == null ? (
                    <span className="suave">não avaliada (n &lt; 30)</span>
                  ) : (
                    <>
                      <span className="font-medium">{numero(c.acima)}</span> <span className="suave">de {numero(c.lancamentos)}</span>
                    </>
                  )}
                </span>
              </Link>
            </li>
          );
        })}
      </ol>
      <div className="mt-1 grid gap-x-3 sm:grid-cols-[minmax(0,17rem)_1fr_8.5rem]" aria-hidden="true">
        <span className="hidden sm:block" />
        <span className="relative h-5 text-[11px]">
          {marcas.map((m) => (
            <span key={m} className="suave absolute -translate-x-1/2 whitespace-nowrap tabular-nums" style={{ left: `${posicao(m)}%` }}>
              {valorEixo(m)}
            </span>
          ))}
        </span>
      </div>
      <figcaption className="suave mt-2 text-xs">
        Eixo em escala logarítmica (cada marca vale 10 vezes a anterior), comum a todas as categorias. À direita, lançamentos incomuns de
        cada categoria. Clique numa categoria para ver o histograma dela e filtrar a lista.
      </figcaption>
    </figure>
  );
}

/** Porcentagem com 2 casas: com mais, servidor e navegador escrevem o estilo de forma diferente (erro de hidratação). */
const pct = (v: number) => Math.round(v * 100) / 100;

/** Abaixo de R$ 1 o formato compacto arredondaria para "R$ 0". */
const valorEixo = (v: number) => (v < 1 ? moeda(v) : moedaCompacta(v));

function descricaoCategoria(c: CategoriaOutliers) {
  return [
    `${c.nome}: ${numero(c.lancamentos)} lançamentos`,
    `menor ${moeda(c.minimo)} · Q1 ${moeda(c.q1)} · mediana ${moeda(c.mediana)} · Q3 ${moeda(c.q3)} · maior ${moeda(c.maximo)}`,
    c.limite == null ? "não avaliada: menos de 30 lançamentos" : `limite ${moeda(c.limite)} · ${numero(c.acima)} acima`,
  ].join("\n");
}

/** Os nomes da Câmara vêm em maiúsculas e às vezes com ponto final. */
export function nomeCategoria(nome: string) {
  const t = nome.replace(/\.$/, "").toLocaleLowerCase("pt-BR");
  return t.charAt(0).toLocaleUpperCase("pt-BR") + t.slice(1);
}

// ---------------------------------------------------------------- histograma

/**
 * Histograma da categoria em faixas logarítmicas. A altura usa raiz quadrada (dita no eixo), para as poucas faixas
 * da cauda, onde estão os incomuns, não sumirem ao lado das faixas cheias.
 */
export function HistogramaCategoria({ categoria, faixas }: { categoria: CategoriaOutliers; faixas: LaboratorioOutliers["histograma"] }) {
  const maior = Math.max(...faixas.map((f) => f.total), 1);
  const altura = (n: number) => (n === 0 ? 0 : pct(Math.max(1.5, (Math.sqrt(n) / Math.sqrt(maior)) * 100)));
  const a = Math.log10(faixas[0].inicio);
  const b = Math.log10(faixas[faixas.length - 1].fim);
  const posicao = (v: number) => pct(((Math.log10(v) - a) / (b - a)) * 100);
  const marcas = [faixas[0].inicio, categoria.mediana, faixas[faixas.length - 1].fim];

  return (
    <figure>
      <Legenda
        className="mb-3"
        itens={[
          { cor: "bg-slate-400 dark:bg-slate-500", rotulo: "Lançamentos dentro do limite" },
          { cor: "bg-destaque-600 dark:bg-destaque-400", rotulo: "Acima do limite (incomuns)" },
          { cor: "bg-destaque-700 dark:bg-destaque-300", rotulo: categoria.limite != null ? `Linha vertical: limite de ${moeda(categoria.limite)}` : "Sem limite" },
        ]}
      />
      <div className="flex gap-2">
        <div className="suave flex h-48 flex-col justify-between text-right text-[11px] tabular-nums" aria-hidden="true">
          <span>{numero(maior)}</span>
          <span>{numero(Math.round(maior / 4))}</span>
          <span>0</span>
        </div>
        <div className="relative flex-1">
          <ol className="flex h-48 items-end gap-px border-b border-slate-300 dark:border-slate-600">
            {faixas.map((f) => (
              <li
                key={f.inicio}
                className="flex h-full flex-1 flex-col justify-end"
                title={`${moeda(f.inicio)} a ${moeda(f.fim)}: ${numero(f.total)} lançamentos${f.acima ? `, ${numero(f.acima)} acima do limite` : ""}`}
              >
                <span className="sr-only">
                  {moeda(f.inicio)} a {moeda(f.fim)}: {numero(f.total)} lançamentos, {numero(f.acima)} acima do limite
                </span>
                {f.acima > 0 && <span className="w-full rounded-t-sm bg-destaque-600 dark:bg-destaque-400" style={{ height: `${pct(altura(f.total) * (f.acima / f.total))}%` }} />}
                {f.total - f.acima > 0 && (
                  <span
                    className={`w-full bg-slate-400 dark:bg-slate-500 ${f.acima > 0 ? "" : "rounded-t-sm"}`}
                    style={{ height: `${pct(altura(f.total) * ((f.total - f.acima) / f.total))}%` }}
                  />
                )}
              </li>
            ))}
          </ol>
          {categoria.limite != null && categoria.limite >= faixas[0].inicio && categoria.limite <= faixas[faixas.length - 1].fim && (
            <span
              aria-hidden="true"
              className="absolute top-0 bottom-0 w-0.5 bg-destaque-700 dark:bg-destaque-300"
              style={{ left: `${posicao(categoria.limite)}%` }}
            />
          )}
          <div className="relative mt-1 h-4 text-[11px]" aria-hidden="true">
            {marcas.map((m, i) => (
              <span
                key={m}
                className={`suave absolute whitespace-nowrap tabular-nums ${i === 0 ? "" : i === marcas.length - 1 ? "-translate-x-full" : "-translate-x-1/2"}`}
                style={{ left: `${posicao(m)}%` }}
              >
                {valorEixo(m)}
                {i === 1 && " (mediana)"}
              </span>
            ))}
          </div>
        </div>
      </div>
      <figcaption className="suave mt-3 text-xs">
        Valor do lançamento em escala logarítmica (faixas de largura igual no log); altura em escala de raiz quadrada, para as faixas com
        poucos lançamentos continuarem visíveis. Passe o mouse sobre uma barra para ver a faixa e as contagens.
      </figcaption>
    </figure>
  );
}
