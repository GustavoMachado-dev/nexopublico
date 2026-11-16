import { Link } from "react-router";
import { HEAT_BINS } from "~/lib/cores";
import { density, fractionBelow, quantile } from "~/lib/estatistica";
import { FULL_MONTHS, number, percentage } from "~/lib/formato";

/*
 * Gráficos de comparação: mostram um valor entre todos os outros, em vez de só o número. Marcas posicionadas em
 * porcentagem (HTML) e traços em SVG esticado: o texto fica nítido em qualquer largura e tudo sai do servidor.
 * Cada marca tem dica com o valor; o texto ao lado ou abaixo traz os números para quem não vê o gráfico.
 */

/** Posição de v entre lo e hi, em porcentagem (0 a 100). */
function pos(v: number, lo: number, hi: number) {
  return hi === lo ? 50 : Math.min(100, Math.max(0, ((v - lo) / (hi - lo)) * 100));
}

// ---------------------------------------------------------------- comparação de uma métrica

/**
 * O deputado e as medianas da Câmara e do partido em barras com o valor escrito (percentuais na escala real, de 0 a
 * 100%; quantidades do zero ao maior dos três), seguidas da resposta em texto: a posição entre os deputados e a
 * diferença para a mediana da Câmara.
 *
 * @param distribuicao Valores da métrica entre os deputados da legislatura (a base das medianas), para a posição.
 */
export function MetricComparison({
  valor: value,
  medianaCamara: chamberMedian,
  medianaPartido: partyMedian,
  siglaPartido: partyAcronym,
  escala: scale,
  formatar: format,
  distribuicao: distribution,
}: {
  valor: number;
  medianaCamara: number | null;
  medianaPartido: number | null;
  siglaPartido: string;
  escala: "percentual" | "quantidade";
  formatar: (v: number) => string;
  distribuicao?: readonly number[];
}) {
  const items = [
    { rotulo: "Este deputado", valor: value, destaque: true },
    ...(chamberMedian != null ? [{ rotulo: "Mediana da Câmara", valor: chamberMedian, destaque: false }] : []),
    ...(partyMedian != null ? [{ rotulo: `Mediana do ${partyAcronym}`, valor: partyMedian, destaque: false }] : []),
  ];
  const max = scale === "percentual" ? 100 : Math.max(...items.map((i) => i.valor), 0) || 1;

  const sentences: string[] = [];
  if (distribution && distribution.length > 0) {
    const smaller = distribution.filter((v) => v < value).length;
    sentences.push(`Maior que ${percentage((smaller / distribution.length) * 100, 0)} dos ${number(distribution.length)} deputados`);
  }
  if (chamberMedian != null) {
    if (scale === "percentual") {
      const d = value - chamberMedian;
      sentences.push(
        Math.abs(d) < 0.05
          ? "igual à mediana da Câmara"
          : `${d.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 }).replace("-", "")} pontos percentuais ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`,
      );
    } else if (chamberMedian > 0) {
      const d = (value / chamberMedian - 1) * 100;
      sentences.push(Math.abs(d) < 0.5 ? "igual à mediana da Câmara" : `${percentage(Math.abs(d), 0)} ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`);
    }
  }

  return (
    <div className="mt-3 flex flex-col gap-3">
      <dl className="grid grid-cols-[auto_1fr_auto] items-center gap-x-3 gap-y-1.5 text-xs">
        {items.map((i) => (
          <div key={i.rotulo} className="contents">
            <dt className={i.destaque ? "font-medium" : "suave"}>{i.rotulo}</dt>
            <span className="h-2 rounded-sm bg-slate-200 dark:bg-slate-700" aria-hidden="true">
              <span
                className={`block h-full rounded-sm ${i.destaque ? "bg-serie-1" : "bg-slate-400 dark:bg-slate-500"}`}
                style={{ width: `${Math.max(0.5, Math.min(100, (i.valor / max) * 100))}%` }}
              />
            </span>
            <dd className={`text-right tabular-nums ${i.destaque ? "font-semibold" : "font-medium"}`}>{format(i.valor)}</dd>
          </div>
        ))}
      </dl>
      {sentences.length > 0 && <p className="text-xs leading-relaxed">{sentences.join("; ")}.</p>}
    </div>
  );
}

// ---------------------------------------------------------------- curva de distribuição

/**
 * Onde um valor fica entre todos: a densidade estimada dos valores (KDE, lib/estatistica.ts; não uma curva normal,
 * porque as métricas são assimétricas e limitadas), a metade central sombreada (do 1º ao 3º quartil), a mediana e o
 * valor do deputado, rotulado. Abaixo, a resposta em texto: posição, faixa central e se o valor está dentro dela.
 *
 * @param ordenados Valores de todos, em ordem crescente (a base das medianas).
 */
export function DistributionCurve({
  ordenados: sorted,
  valor: value,
  formatar: format,
  formatarEixo: formatAxis,
  unidade: unit,
  comparacaoExtra: extraComparison,
}: {
  ordenados: readonly number[];
  valor: number;
  formatar: (v: number) => string;
  formatarEixo: (v: number) => string;
  /** O que cada valor é, no plural ("deputados"). */
  unidade: string;
  /** Frase a mais no fim do texto (ex.: a mediana do partido). */
  comparacaoExtra?: string;
}) {
  if (sorted.length < 10) return null;
  const lo = Math.min(0, sorted[0]);
  const hi = sorted[sorted.length - 1];
  const points = density(sorted, lo, hi, 120);
  const ymax = Math.max(...points.map((p) => p.y));
  const X = (v: number) => ((v - lo) / (hi - lo)) * 100;
  const Y = (y: number) => 40 - (y / ymax) * 38;
  const path = (from: number, until: number) => {
    const segment = points.filter((p) => p.x >= from && p.x <= until);
    if (segment.length === 0) return "";
    return `M${X(segment[0].x)},40 ${segment.map((p) => `L${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ")} L${X(segment[segment.length - 1].x)},40Z`;
  };
  const line = points.map((p, i) => `${i ? "L" : "M"}${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ");
  const q1 = quantile(sorted, 0.25);
  const med = quantile(sorted, 0.5);
  const q3 = quantile(sorted, 0.75);
  const below = fractionBelow(sorted, value);
  const valuePos = Math.min(100, Math.max(0, X(value)));
  const stride = roundWidth((hi - lo) / 4);
  const ticks = Array.from({ length: Math.floor((hi - lo) / stride) + 1 }, (_, i) => lo + i * stride);
  const situation = value < q1 ? "abaixo dela" : value > q3 ? "acima dela" : "dentro dela";

  return (
    <figure className="mt-3 flex flex-col gap-1">
      {/* Rótulo do deputado sobre o gráfico, alinhado para não sair do cartão nas pontas. */}
      <div className="relative h-5 text-xs font-semibold text-serie-1">
        <span
          className={`absolute whitespace-nowrap tabular-nums ${valuePos > 70 ? "-translate-x-full" : valuePos < 30 ? "" : "-translate-x-1/2"}`}
          style={{ left: `${valuePos}%` }}
        >
          Este deputado: {format(value)}
        </span>
      </div>
      <div className="relative h-24" role="img" aria-label={`Distribuição dos ${number(sorted.length)} ${unit}; este deputado em ${format(value)}, maior que ${percentage(below * 100, 0)} deles.`}>
        <svg viewBox="0 0 100 40" preserveAspectRatio="none" className="absolute inset-0 h-full w-full" aria-hidden="true">
          <path d={path(lo, hi)} className="fill-slate-300/60 dark:fill-slate-600/50" />
          <path d={path(q1, q3)} className="fill-serie-1/30" />
          <path d={line} fill="none" className="stroke-slate-500 dark:stroke-slate-400" strokeWidth={1.5} vectorEffect="non-scaling-stroke" />
        </svg>
        <span className="absolute inset-y-0 border-l-2 border-dashed border-slate-700 dark:border-slate-200" style={{ left: `${X(med)}%` }} aria-hidden="true" />
        <span className="absolute inset-y-0 w-0.5 -translate-x-1/2 bg-serie-1" style={{ left: `${valuePos}%` }} aria-hidden="true" />
      </div>
      <div className="relative h-4 border-t border-slate-300 dark:border-slate-600" aria-hidden="true">
        {ticks.map((t, i) => (
          <span
            key={t}
            className={`suave absolute pt-0.5 text-[10px] whitespace-nowrap tabular-nums ${i === 0 ? "" : X(t) > 95 ? "-translate-x-full" : "-translate-x-1/2"}`}
            style={{ left: `${X(t)}%` }}
          >
            {formatAxis(t)}
          </span>
        ))}
      </div>
      <ul className="suave mt-1 flex flex-wrap gap-x-4 gap-y-1 text-[11px]">
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-2.5 w-3 rounded-sm bg-serie-1/30" aria-hidden="true" /> metade central: {format(q1)} a {format(q3)}
        </li>
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-3 border-l-2 border-dashed border-slate-700 dark:border-slate-200" aria-hidden="true" /> mediana: {format(med)}
        </li>
      </ul>
      <figcaption className="mt-2 flex flex-col gap-1">
        <p className="text-xs leading-relaxed">
          Maior que {percentage(below * 100, 0)} dos {number(sorted.length)} {unit}. A metade central vai de {format(q1)} a{" "}
          {format(q3)}; este deputado está {situation}.{extraComparison ? ` ${extraComparison}` : ""}
        </p>
        <p className="suave text-[11px] leading-relaxed">
          A curva é a densidade estimada a partir dos valores de todos os {unit} (não uma curva normal: os valores são
          assimétricos e têm teto).
        </p>
      </figcaption>
    </figure>
  );
}

// ---------------------------------------------------------------- pontos por grupo

export type Point = { chave: string; rotulo: string; detalhe?: string; valor: number; peso?: number; href?: string };

/**
 * Um ponto por grupo numa escala ajustada aos dados (não começa em zero: o subtítulo de quem usa deve dizer isso),
 * com uma linha de referência. Para comparar médias próximas, que em barras ficariam quase do mesmo tamanho.
 */
export function DotChart({
  pontos: points,
  referencia: reference,
  formatar: format,
  formatarEixo: formatAxis = format,
}: {
  pontos: readonly Point[];
  referencia?: { valor: number; rotulo: string };
  formatar: (v: number) => string;
  formatarEixo?: (v: number) => string;
}) {
  if (points.length === 0) return null;
  const values = points.map((p) => p.valor).concat(reference ? [reference.valor] : []);
  const [lo, hi] = roundedScale(Math.min(...values), Math.max(...values));
  const ticks = Array.from({ length: 3 }, (_, i) => lo + ((hi - lo) * i) / 2);
  const weights = points.map((p) => p.peso ?? 1);
  const maxWeight = Math.max(...weights);
  return (
    <figure className="flex flex-col gap-1">
      <div className="relative">
        {reference && (
          <div className="pointer-events-none absolute inset-y-0 right-24 left-28 sm:left-36" aria-hidden="true">
            <span className="absolute inset-y-0 border-l border-dashed border-slate-500 dark:border-slate-400" style={{ left: `${pos(reference.valor, lo, hi)}%` }} />
          </div>
        )}
        <ul className="flex flex-col">
          {points.map((p) => {
            const size = 6 + Math.round(((p.peso ?? 1) / maxWeight) * 8);
            const label = (
              <>
                {p.rotulo} {p.detalhe && <span className="suave text-xs">{p.detalhe}</span>}
              </>
            );
            return (
              <li key={p.chave} className="grid grid-cols-[7rem_1fr_6rem] items-center gap-0 text-sm sm:grid-cols-[9rem_1fr_6rem]">
                <span className="truncate pr-3">{p.href ? <Link to={p.href} className="hover:underline">{label}</Link> : label}</span>
                <span className="relative h-6 border-b border-slate-200 dark:border-slate-700">
                  <span
                    className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-serie-1 ring-2 ring-white dark:ring-slate-900"
                    style={{ left: `${pos(p.valor, lo, hi)}%`, width: size, height: size }}
                    title={`${p.rotulo}: ${format(p.valor)}${p.detalhe ? ` (${p.detalhe})` : ""}`}
                  />
                </span>
                <span className="pl-3 text-right text-xs font-medium tabular-nums">{format(p.valor)}</span>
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
            {formatAxis(t)}
          </span>
        ))}
      </div>
      {reference && (
        <figcaption className="suave mt-1 text-xs">
          ┆ {reference.rotulo}: <span className="font-medium tabular-nums">{format(reference.valor)}</span>
        </figcaption>
      )}
    </figure>
  );
}

/** Extremos arredondados para baixo e para cima numa unidade "redonda" (1, 2 ou 5 × 10^n), com folga. */
export function roundedScale(min: number, max: number): [number, number] {
  const amplitude = Math.max(max - min, Math.abs(max) * 0.05, 1);
  const raw = amplitude / 4;
  const power = 10 ** Math.floor(Math.log10(raw));
  const stride = [1, 2, 5, 10].map((m) => m * power).find((p) => p >= raw) ?? 10 * power;
  return [Math.floor(min / stride) * stride, Math.ceil(max / stride) * stride];
}

// ---------------------------------------------------------------- histograma

/** Maior largura "redonda" (1, 2, 2,5 ou 5 × 10^n) que não passa de alvo. */
function roundWidth(target: number): number {
  const power = 10 ** Math.floor(Math.log10(target));
  return [5, 2.5, 2, 1].map((m) => m * power).find((l) => l <= target) ?? power;
}

/**
 * Quantos itens caem em cada faixa de valor (faixas de largura igual, a partir de zero), com a contagem escrita em
 * cada coluna e o início das faixas no eixo. Responde "como os valores se distribuem".
 */
export function Histogram({
  valores: values,
  formatarFaixa: formatRange,
  unidade: unit,
  faixas: bins = 12,
}: {
  valores: readonly number[];
  /** Texto curto do limite de uma faixa no eixo (ex.: "400 mil"). */
  formatarFaixa: (v: number) => string;
  /** O que cada item é, no plural (ex.: "deputados"). */
  unidade: string;
  faixas?: number;
}) {
  if (values.length === 0) return null;
  const max = Math.max(...values);
  const width = roundWidth(Math.max(max, 1) / bins);
  const n = Math.max(1, Math.ceil((max + 1e-9) / width));
  const counts = Array.from({ length: n }, () => 0);
  for (const v of values) counts[Math.min(n - 1, Math.floor(v / width))]++;
  const largest = Math.max(...counts);
  return (
    <figure className="flex flex-col gap-1">
      <div className="flex h-36 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600">
        {counts.map((c, i) => (
          <div
            key={i}
            className="flex h-full flex-1 flex-col items-center justify-end gap-0.5"
            title={`${formatRange(i * width)} a ${formatRange((i + 1) * width)}: ${number(c)} ${unit}`}
          >
            {c > 0 && <span className="text-[10px] font-medium tabular-nums">{number(c)}</span>}
            <span className="w-full rounded-t-sm bg-serie-1/70" style={{ height: `${(c / largest) * 100}%` }} />
          </div>
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {counts.map((_, i) => (
          <span key={i} className="suave flex-1 text-center text-[10px] whitespace-nowrap tabular-nums">
            {i % 2 === 0 ? formatRange(i * width) : ""}
          </span>
        ))}
      </div>
      <figcaption className="suave text-[11px]">
        Cada coluna é uma faixa de {formatRange(width)}; o número em cima é a quantidade de {unit} na faixa. O eixo
        mostra o início das faixas.
      </figcaption>
    </figure>
  );
}

// ---------------------------------------------------------------- mapa de quadrados

/** Posição aproximada de cada UF no mapa (coluna, linha), numa grade de 6 × 8. */
const STATE_POSITION: Record<string, [number, number]> = {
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
export function StateMap({
  ufs: states,
  href,
  formatar: format,
  formatarCurto: formatShort = format,
}: {
  ufs: readonly { uf: string; valor: number; deputados: number }[];
  href: (stateCode: string) => string;
  formatar: (v: number) => string;
  formatarCurto?: (v: number) => string;
}) {
  const present = states.filter((u) => STATE_POSITION[u.uf]);
  if (present.length === 0) return null;
  const vs = present.map((u) => u.valor);
  const lo = Math.min(...vs);
  const hi = Math.max(...vs);
  const range = (v: number) => (hi === lo ? 3 : Math.min(5, 1 + Math.floor(((v - lo) / (hi - lo)) * 5)));
  const order = [...present].sort((a, b) => b.valor - a.valor);
  return (
    <div className="flex flex-col gap-6 sm:flex-row sm:items-start">
      <div className="grid w-full max-w-[22rem] grid-cols-6 gap-1" role="list">
        {present.map((u) => {
          const [c, l] = STATE_POSITION[u.uf];
          const f = range(u.valor);
          return (
            <Link
              key={u.uf}
              to={href(u.uf)}
              preventScrollReset
              role="listitem"
              className="flex aspect-square flex-col justify-between rounded-md p-1.5 text-xs leading-none transition hover:ring-2 hover:ring-slate-900 dark:hover:ring-white"
              style={{ gridColumn: c, gridRow: l, backgroundColor: HEAT_BINS[f - 1].fundo, color: HEAT_BINS[f - 1].texto }}
              title={`${u.uf}: ${format(u.valor)} por deputado (${number(u.deputados)} deputados)`}
            >
              <span className="font-semibold">{u.uf}</span>
              <span className="hidden text-[10px] tabular-nums sm:block">{formatShort(u.valor)}</span>
            </Link>
          );
        })}
      </div>
      <div className="flex min-w-0 flex-col gap-3 text-sm">
        <ul className="flex flex-col gap-1" aria-label="Faixas da escala">
          {[1, 2, 3, 4, 5].map((f) => (
            <li key={f} className="flex items-center gap-2 text-xs tabular-nums">
              <span className="size-3.5 rounded-sm" style={{ backgroundColor: HEAT_BINS[f - 1].fundo }} aria-hidden="true" />
              {formatShort(lo + ((hi - lo) * (f - 1)) / 5)} a {formatShort(lo + ((hi - lo) * f) / 5)}
            </li>
          ))}
        </ul>
        <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-xs dark:border-slate-700">
          <dt className="rotulo text-[11px]">Maiores médias</dt>
          {order.slice(0, 3).map((u) => (
            <dd key={u.uf} className="flex justify-between gap-3">
              <span>{u.uf}</span>
              <span className="font-medium tabular-nums">{format(u.valor)}</span>
            </dd>
          ))}
          <dt className="rotulo mt-2 text-[11px]">Menores médias</dt>
          {order.slice(-3).reverse().map((u) => (
            <dd key={u.uf} className="flex justify-between gap-3">
              <span>{u.uf}</span>
              <span className="font-medium tabular-nums">{format(u.valor)}</span>
            </dd>
          ))}
        </dl>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- gasto por mês

const MONTH_INITIALS = ["J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"];

/**
 * Gasto de cada mês em colunas (do zero ao maior mês), com a inicial do mês embaixo e o valor na dica; acima, a
 * média dos meses com gasto e o maior mês, escritos.
 */
export function SpendingByMonth({ valores: values, ano: year, formatar: format }: { valores: readonly number[]; ano: number; formatar: (v: number) => string }) {
  const max = Math.max(...values);
  if (!(max > 0)) return null;
  const withSpending = values.filter((v) => v > 0);
  const mean = withSpending.reduce((s, v) => s + v, 0) / withSpending.length;
  const largest = values.indexOf(max);
  return (
    <figure className="flex flex-col gap-1.5">
      <figcaption className="flex flex-wrap justify-between gap-x-3 text-[11px]">
        <span className="font-medium">Gasto por mês em {year}</span>
        <span className="suave tabular-nums">
          média {format(mean)} · maior {FULL_MONTHS[largest].slice(0, 3).toLowerCase()}, {format(max)}
        </span>
      </figcaption>
      <div
        className="flex h-12 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600"
        role="img"
        aria-label={values.map((v, i) => `${FULL_MONTHS[i]}: ${format(v)}`).join("; ")}
      >
        {values.map((v, i) => (
          <span
            key={i}
            className={`flex-1 rounded-t-sm ${i === largest ? "bg-serie-1" : "bg-serie-1/55"}`}
            style={{ height: `${(v / max) * 100}%` }}
            title={`${FULL_MONTHS[i]} de ${year}: ${format(v)}`}
          />
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {MONTH_INITIALS.map((l, i) => (
          <span key={i} className="suave flex-1 text-center text-[10px]">
            {l}
          </span>
        ))}
      </div>
    </figure>
  );
}
