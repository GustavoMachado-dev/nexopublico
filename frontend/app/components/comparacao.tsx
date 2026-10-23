import { Link } from "react-router";
import { FAIXAS_CALOR } from "~/lib/cores";
import { MESES_COMPLETOS, numero, percentual } from "~/lib/formato";

/*
 * Gráficos de comparação: mostram um valor entre todos os outros, em vez de só o número. Marcas posicionadas em
 * porcentagem (HTML) e traços em SVG esticado: o texto fica nítido em qualquer largura e tudo sai do servidor.
 * Cada marca tem dica com o valor; o texto ao lado ou abaixo traz os números para quem não vê o gráfico.
 */

/** Posição de v entre lo e hi, em porcentagem (0 a 100). */
function pos(v: number, lo: number, hi: number) {
  return hi === lo ? 50 : Math.min(100, Math.max(0, ((v - lo) / (hi - lo)) * 100));
}

// ---------------------------------------------------------------- régua

/**
 * Régua de um cartão de métrica: um traço por deputado (os valores da legislatura), a mediana da Câmara (linha
 * cheia), a do partido (tracejada) e o deputado (ponto).
 */
export function Regua({
  valores,
  valor,
  medianaCamara,
  medianaPartido,
  siglaPartido,
  formatar,
}: {
  valores: readonly number[];
  valor: number;
  medianaCamara: number | null;
  medianaPartido: number | null;
  siglaPartido: string;
  formatar: (v: number) => string;
}) {
  if (valores.length < 2) return null;
  const lo = valores[0];
  const hi = valores[valores.length - 1];
  const abaixo = valores.filter((v) => v < valor).length;
  const tracos = valores.map((v) => `M${pos(v, lo, hi).toFixed(2)} 0V10`).join("");
  return (
    <div className="mt-3 flex flex-col gap-1">
      <div
        className="relative h-5"
        role="img"
        aria-label={`Acima de ${percentual((abaixo / valores.length) * 100, 0)} dos ${numero(valores.length)} deputados da legislatura.`}
      >
        <svg viewBox="0 0 100 10" preserveAspectRatio="none" className="absolute inset-x-0 top-1 h-3 w-full overflow-visible" aria-hidden="true">
          <path d={tracos} className="stroke-slate-400/45 dark:stroke-slate-500/45" strokeWidth={1} vectorEffect="non-scaling-stroke" fill="none" />
        </svg>
        {medianaCamara != null && (
          <span className="absolute top-0 h-5 w-0.5 -translate-x-1/2 bg-slate-600 dark:bg-slate-300" style={{ left: `${pos(medianaCamara, lo, hi)}%` }} title={`Mediana da Câmara: ${formatar(medianaCamara)}`} />
        )}
        {medianaPartido != null && (
          <span
            className="absolute top-0 h-5 -translate-x-1/2 border-l-2 border-dashed border-slate-600 dark:border-slate-300"
            style={{ left: `${pos(medianaPartido, lo, hi)}%` }}
            title={`Mediana do ${siglaPartido}: ${formatar(medianaPartido)}`}
          />
        )}
        <span
          className="absolute top-1/2 size-3 -translate-x-1/2 -translate-y-1/2 rounded-full bg-serie-1 ring-2 ring-white dark:ring-slate-900"
          style={{ left: `${pos(valor, lo, hi)}%` }}
          title={`Este deputado: ${formatar(valor)}`}
        />
      </div>
      <div className="suave flex justify-between text-[11px] tabular-nums" aria-hidden="true">
        <span>{formatar(lo)}</span>
        <span>{formatar(hi)}</span>
      </div>
      <div className="suave flex flex-wrap gap-x-3 text-[11px]" aria-hidden="true">
        <span>│ Câmara</span>
        <span>┆ {siglaPartido}</span>
        <span className="text-serie-1">● deputado</span>
      </div>
    </div>
  );
}

/** Poucas barras horizontais lado a lado (o deputado e as medianas), do zero ao maior valor. */
export function BarrasComparadas({ itens, formatar }: { itens: readonly { rotulo: string; valor: number; destaque?: boolean }[]; formatar: (v: number) => string }) {
  const max = Math.max(...itens.map((i) => i.valor), 0) || 1;
  return (
    <dl className="mt-3 grid grid-cols-[auto_1fr_auto] items-center gap-x-3 gap-y-1 text-xs">
      {itens.map((i) => (
        <div key={i.rotulo} className="contents">
          <dt className="suave">{i.rotulo}</dt>
          <span className="h-2 rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
            <span className={`block h-full rounded-sm ${i.destaque ? "bg-serie-1" : "bg-slate-400 dark:bg-slate-500"}`} style={{ width: `${Math.max(1, (i.valor / max) * 100)}%` }} />
          </span>
          <dd className="text-right font-medium tabular-nums">{formatar(i.valor)}</dd>
        </div>
      ))}
    </dl>
  );
}

// ---------------------------------------------------------------- pontos por grupo

export type Ponto = { chave: string; rotulo: string; detalhe?: string; valor: number; peso?: number; href?: string };

/**
 * Um ponto por grupo numa escala ajustada aos dados (não começa em zero: o subtítulo de quem usa deve dizer isso),
 * com uma linha de referência. Para comparar médias próximas, que em barras ficariam quase do mesmo tamanho.
 */
export function GraficoPontos({
  pontos,
  referencia,
  formatar,
  formatarEixo = formatar,
}: {
  pontos: readonly Ponto[];
  referencia?: { valor: number; rotulo: string };
  formatar: (v: number) => string;
  formatarEixo?: (v: number) => string;
}) {
  if (pontos.length === 0) return null;
  const valores = pontos.map((p) => p.valor).concat(referencia ? [referencia.valor] : []);
  const [lo, hi] = escalaArredondada(Math.min(...valores), Math.max(...valores));
  const ticks = Array.from({ length: 3 }, (_, i) => lo + ((hi - lo) * i) / 2);
  const pesos = pontos.map((p) => p.peso ?? 1);
  const maxPeso = Math.max(...pesos);
  return (
    <figure className="flex flex-col gap-1">
      <div className="relative">
        {referencia && (
          <div className="pointer-events-none absolute inset-y-0 right-24 left-28 sm:left-36" aria-hidden="true">
            <span className="absolute inset-y-0 border-l border-dashed border-slate-500 dark:border-slate-400" style={{ left: `${pos(referencia.valor, lo, hi)}%` }} />
          </div>
        )}
        <ul className="flex flex-col">
          {pontos.map((p) => {
            const tamanho = 6 + Math.round(((p.peso ?? 1) / maxPeso) * 8);
            const rotulo = (
              <>
                {p.rotulo} {p.detalhe && <span className="suave text-xs">{p.detalhe}</span>}
              </>
            );
            return (
              <li key={p.chave} className="grid grid-cols-[7rem_1fr_6rem] items-center gap-0 text-sm sm:grid-cols-[9rem_1fr_6rem]">
                <span className="truncate pr-3">{p.href ? <Link to={p.href} className="hover:underline">{rotulo}</Link> : rotulo}</span>
                <span className="relative h-6 border-b border-slate-200 dark:border-slate-700">
                  <span
                    className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-serie-1 ring-2 ring-white dark:ring-slate-900"
                    style={{ left: `${pos(p.valor, lo, hi)}%`, width: tamanho, height: tamanho }}
                    title={`${p.rotulo}: ${formatar(p.valor)}${p.detalhe ? ` (${p.detalhe})` : ""}`}
                  />
                </span>
                <span className="pl-3 text-right text-xs font-medium tabular-nums">{formatar(p.valor)}</span>
              </li>
            );
          })}
        </ul>
      </div>
      <div className="relative mr-24 ml-28 h-4 sm:ml-36" aria-hidden="true">
        {ticks.map((t, i) => (
          <span
            key={t}
            className={`suave absolute text-[11px] whitespace-nowrap tabular-nums ${i === 0 ? "" : i === ticks.length - 1 ? "-translate-x-full" : "-translate-x-1/2"}`}
            style={{ left: `${pos(t, lo, hi)}%` }}
          >
            {formatarEixo(t)}
          </span>
        ))}
      </div>
      {referencia && (
        <figcaption className="suave mt-1 text-xs">
          ┆ {referencia.rotulo}: <span className="font-medium tabular-nums">{formatar(referencia.valor)}</span>
        </figcaption>
      )}
    </figure>
  );
}

/** Extremos arredondados para baixo e para cima numa unidade "redonda" (1, 2 ou 5 × 10^n), com folga. */
export function escalaArredondada(min: number, max: number): [number, number] {
  const amplitude = Math.max(max - min, Math.abs(max) * 0.05, 1);
  const bruto = amplitude / 4;
  const potencia = 10 ** Math.floor(Math.log10(bruto));
  const passo = [1, 2, 5, 10].map((m) => m * potencia).find((p) => p >= bruto) ?? 10 * potencia;
  return [Math.floor(min / passo) * passo, Math.ceil(max / passo) * passo];
}

// ---------------------------------------------------------------- distribuição

/**
 * Todos os itens como pontos empilhados ao longo de uma escala que começa em zero; os `destacar` primeiros (a lista
 * já vem ordenada do maior para o menor) em cor. Mostra se os maiores estão longe dos demais.
 */
export function DistribuicaoPontos({
  itens,
  destacar,
  formatar,
}: {
  itens: readonly { chave: string | number; nome: string; detalhe?: string; valor: number; href?: string }[];
  destacar: number;
  formatar: (v: number) => string;
}) {
  if (itens.length === 0) return null;
  const hi = escalaArredondada(0, Math.max(...itens.map((i) => i.valor)))[1];
  const L = 600;
  const r = 3.2;
  const passo = r * 2.15;
  const colunas = Math.floor(L / passo);
  const pilhas = new Map<number, number>();
  const marcados = new Set(itens.slice(0, destacar).map((i) => i.chave));
  const pontos = [...itens].reverse().map((i) => {
    const c = Math.min(colunas - 1, Math.floor((i.valor / hi) * colunas));
    const k = pilhas.get(c) ?? 0;
    pilhas.set(c, k + 1);
    return { ...i, cx: c * passo + r, k };
  });
  const altura = Math.max(...[...pilhas.values()]) * passo + r;
  return (
    <figure className="flex flex-col gap-1">
      <svg viewBox={`0 0 ${L} ${altura}`} className="h-auto w-full" role="img" aria-label={`${numero(itens.length)} deputados; os ${destacar} maiores em destaque.`}>
        {pontos.map((p) => {
          const circulo = (
            <circle cx={p.cx} cy={altura - r - p.k * passo} r={r} className={marcados.has(p.chave) ? "fill-serie-1" : "fill-slate-400/70 dark:fill-slate-500/70"}>
              <title>{`${p.nome}${p.detalhe ? ` (${p.detalhe})` : ""}: ${formatar(p.valor)}`}</title>
            </circle>
          );
          return p.href && marcados.has(p.chave) ? (
            <a key={p.chave} href={p.href}>
              {circulo}
            </a>
          ) : (
            <g key={p.chave}>{circulo}</g>
          );
        })}
      </svg>
      <div className="relative h-4 border-t border-slate-200 dark:border-slate-700" aria-hidden="true">
        {[0, 0.25, 0.5, 0.75, 1].map((f) => (
          <span key={f} className={`suave absolute pt-0.5 text-[11px] whitespace-nowrap tabular-nums ${f === 0 ? "" : f === 1 ? "-translate-x-full" : "-translate-x-1/2"}`} style={{ left: `${f * 100}%` }}>
            {formatar(hi * f)}
          </span>
        ))}
      </div>
    </figure>
  );
}

// ---------------------------------------------------------------- mapa de quadrados

/** Posição aproximada de cada UF no mapa (coluna, linha), numa grade de 6 × 8. */
const POSICAO_UF: Record<string, [number, number]> = {
  RR: [2, 1], AP: [4, 1],
  AM: [2, 2], PA: [3, 2], MA: [4, 2], CE: [5, 2], RN: [6, 2],
  AC: [1, 3], RO: [2, 3], MT: [3, 3], TO: [4, 3], PI: [5, 3], PB: [6, 3],
  MS: [3, 4], GO: [4, 4], BA: [5, 4], PE: [6, 4],
  SP: [3, 5], DF: [4, 5], MG: [5, 5], AL: [6, 5],
  PR: [3, 6], RJ: [4, 6], ES: [5, 6], SE: [6, 6],
  SC: [3, 7],
  RS: [3, 8],
};

/**
 * Um quadrado por UF, na posição aproximada do mapa, com a escala de calor (verde = menor, vermelho = maior) em cinco
 * faixas iguais entre o menor e o maior valor. Cada quadrado é um link (funciona sem JavaScript).
 */
export function MapaUf({
  ufs,
  href,
  formatar,
  formatarCurto = formatar,
}: {
  ufs: readonly { uf: string; valor: number; deputados: number }[];
  href: (uf: string) => string;
  formatar: (v: number) => string;
  formatarCurto?: (v: number) => string;
}) {
  const presentes = ufs.filter((u) => POSICAO_UF[u.uf]);
  if (presentes.length === 0) return null;
  const vs = presentes.map((u) => u.valor);
  const lo = Math.min(...vs);
  const hi = Math.max(...vs);
  const faixa = (v: number) => (hi === lo ? 3 : Math.min(5, 1 + Math.floor(((v - lo) / (hi - lo)) * 5)));
  const ordem = [...presentes].sort((a, b) => b.valor - a.valor);
  return (
    <div className="flex flex-col gap-6 sm:flex-row sm:items-start">
      <div className="grid w-full max-w-[22rem] grid-cols-6 gap-1" role="list">
        {presentes.map((u) => {
          const [c, l] = POSICAO_UF[u.uf];
          const f = faixa(u.valor);
          return (
            <Link
              key={u.uf}
              to={href(u.uf)}
              preventScrollReset
              role="listitem"
              className="flex aspect-square flex-col justify-between rounded-md p-1.5 text-xs leading-none transition hover:ring-2 hover:ring-slate-900 dark:hover:ring-white"
              style={{ gridColumn: c, gridRow: l, backgroundColor: FAIXAS_CALOR[f - 1].fundo, color: FAIXAS_CALOR[f - 1].texto }}
              title={`${u.uf}: ${formatar(u.valor)} por deputado (${numero(u.deputados)} deputados)`}
            >
              <span className="font-semibold">{u.uf}</span>
              <span className="hidden text-[10px] tabular-nums sm:block">{formatarCurto(u.valor)}</span>
            </Link>
          );
        })}
      </div>
      <div className="flex min-w-0 flex-col gap-3 text-sm">
        <ul className="flex flex-col gap-1" aria-label="Faixas da escala">
          {[1, 2, 3, 4, 5].map((f) => (
            <li key={f} className="flex items-center gap-2 text-xs tabular-nums">
              <span className="size-3.5 rounded-sm" style={{ backgroundColor: FAIXAS_CALOR[f - 1].fundo }} aria-hidden="true" />
              {formatarCurto(lo + ((hi - lo) * (f - 1)) / 5)} a {formatarCurto(lo + ((hi - lo) * f) / 5)}
            </li>
          ))}
        </ul>
        <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-xs dark:border-slate-700">
          <dt className="rotulo text-[11px]">Maiores médias</dt>
          {ordem.slice(0, 3).map((u) => (
            <dd key={u.uf} className="flex justify-between gap-3">
              <span>{u.uf}</span>
              <span className="font-medium tabular-nums">{formatar(u.valor)}</span>
            </dd>
          ))}
          <dt className="rotulo mt-2 text-[11px]">Menores médias</dt>
          {ordem.slice(-3).reverse().map((u) => (
            <dd key={u.uf} className="flex justify-between gap-3">
              <span>{u.uf}</span>
              <span className="font-medium tabular-nums">{formatar(u.valor)}</span>
            </dd>
          ))}
        </dl>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- minigráfico

/** Doze meses em linha com área, do zero ao maior mês; o pico fica marcado e escrito. */
export function Minigrafico({ valores, ano, formatar }: { valores: readonly number[]; ano: number; formatar: (v: number) => string }) {
  const max = Math.max(...valores);
  if (!(max > 0)) return null;
  const x = (i: number) => (i / (valores.length - 1)) * 100;
  const y = (v: number) => 30 - (v / max) * 26;
  const linha = valores.map((v, i) => `${x(i).toFixed(2)},${y(v).toFixed(2)}`).join(" ");
  const pico = valores.indexOf(max);
  return (
    <div className="flex flex-col gap-1">
      <div className="relative h-10">
        <svg viewBox="0 0 100 30" preserveAspectRatio="none" className="absolute inset-0 h-full w-full" aria-hidden="true">
          <polygon points={`0,30 ${linha} 100,30`} className="fill-serie-1/15" />
          <line x1="0" x2="100" y1="30" y2="30" className="stroke-slate-200 dark:stroke-slate-700" vectorEffect="non-scaling-stroke" />
          <polyline points={linha} fill="none" className="stroke-serie-1" strokeWidth={2} strokeLinejoin="round" vectorEffect="non-scaling-stroke" />
        </svg>
        <span
          className="absolute size-2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-serie-1 ring-2 ring-white dark:ring-slate-900"
          style={{ left: `${x(pico)}%`, top: `${(y(max) / 30) * 100}%` }}
          aria-hidden="true"
        />
      </div>
      <span className="suave text-[11px]">
        Gasto mensal em {ano}; pico em {MESES_COMPLETOS[pico].toLowerCase()} ({formatar(max)})
      </span>
    </div>
  );
}
