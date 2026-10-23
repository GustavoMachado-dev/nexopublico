import { Link } from "react-router";
import { FAIXAS_CALOR } from "~/lib/cores";
import { densidade, fracaoAbaixo, quantil } from "~/lib/estatistica";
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

// ---------------------------------------------------------------- comparação de uma métrica

/**
 * O deputado e as medianas da Câmara e do partido em barras com o valor escrito (percentuais na escala real, de 0 a
 * 100%; quantidades do zero ao maior dos três), seguidas da resposta em texto: a posição entre os deputados e a
 * diferença para a mediana da Câmara.
 *
 * @param distribuicao Valores da métrica entre os deputados da legislatura (a base das medianas), para a posição.
 */
export function ComparacaoMetrica({
  valor,
  medianaCamara,
  medianaPartido,
  siglaPartido,
  escala,
  formatar,
  distribuicao,
}: {
  valor: number;
  medianaCamara: number | null;
  medianaPartido: number | null;
  siglaPartido: string;
  escala: "percentual" | "quantidade";
  formatar: (v: number) => string;
  distribuicao?: readonly number[];
}) {
  const itens = [
    { rotulo: "Este deputado", valor, destaque: true },
    ...(medianaCamara != null ? [{ rotulo: "Mediana da Câmara", valor: medianaCamara, destaque: false }] : []),
    ...(medianaPartido != null ? [{ rotulo: `Mediana do ${siglaPartido}`, valor: medianaPartido, destaque: false }] : []),
  ];
  const max = escala === "percentual" ? 100 : Math.max(...itens.map((i) => i.valor), 0) || 1;

  const frases: string[] = [];
  if (distribuicao && distribuicao.length > 0) {
    const menores = distribuicao.filter((v) => v < valor).length;
    frases.push(`Maior que ${percentual((menores / distribuicao.length) * 100, 0)} dos ${numero(distribuicao.length)} deputados`);
  }
  if (medianaCamara != null) {
    if (escala === "percentual") {
      const d = valor - medianaCamara;
      frases.push(
        Math.abs(d) < 0.05
          ? "igual à mediana da Câmara"
          : `${d.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 }).replace("-", "")} pontos percentuais ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`,
      );
    } else if (medianaCamara > 0) {
      const d = (valor / medianaCamara - 1) * 100;
      frases.push(Math.abs(d) < 0.5 ? "igual à mediana da Câmara" : `${percentual(Math.abs(d), 0)} ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`);
    }
  }

  return (
    <div className="mt-3 flex flex-col gap-3">
      <dl className="grid grid-cols-[auto_1fr_auto] items-center gap-x-3 gap-y-1.5 text-xs">
        {itens.map((i) => (
          <div key={i.rotulo} className="contents">
            <dt className={i.destaque ? "font-medium" : "suave"}>{i.rotulo}</dt>
            <span className="h-2 rounded-sm bg-slate-200 dark:bg-slate-700" aria-hidden="true">
              <span
                className={`block h-full rounded-sm ${i.destaque ? "bg-serie-1" : "bg-slate-400 dark:bg-slate-500"}`}
                style={{ width: `${Math.max(0.5, Math.min(100, (i.valor / max) * 100))}%` }}
              />
            </span>
            <dd className={`text-right tabular-nums ${i.destaque ? "font-semibold" : "font-medium"}`}>{formatar(i.valor)}</dd>
          </div>
        ))}
      </dl>
      {frases.length > 0 && <p className="text-xs leading-relaxed">{frases.join("; ")}.</p>}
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
export function CurvaDistribuicao({
  ordenados,
  valor,
  formatar,
  formatarEixo,
  unidade,
  comparacaoExtra,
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
  if (ordenados.length < 10) return null;
  const lo = Math.min(0, ordenados[0]);
  const hi = ordenados[ordenados.length - 1];
  const pontos = densidade(ordenados, lo, hi, 120);
  const ymax = Math.max(...pontos.map((p) => p.y));
  const X = (v: number) => ((v - lo) / (hi - lo)) * 100;
  const Y = (y: number) => 40 - (y / ymax) * 38;
  const caminho = (de: number, ate: number) => {
    const trecho = pontos.filter((p) => p.x >= de && p.x <= ate);
    if (trecho.length === 0) return "";
    return `M${X(trecho[0].x)},40 ${trecho.map((p) => `L${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ")} L${X(trecho[trecho.length - 1].x)},40Z`;
  };
  const linha = pontos.map((p, i) => `${i ? "L" : "M"}${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ");
  const q1 = quantil(ordenados, 0.25);
  const med = quantil(ordenados, 0.5);
  const q3 = quantil(ordenados, 0.75);
  const abaixo = fracaoAbaixo(ordenados, valor);
  const posValor = Math.min(100, Math.max(0, X(valor)));
  const passo = larguraRedonda((hi - lo) / 4);
  const ticks = Array.from({ length: Math.floor((hi - lo) / passo) + 1 }, (_, i) => lo + i * passo);
  const situacao = valor < q1 ? "abaixo dela" : valor > q3 ? "acima dela" : "dentro dela";

  return (
    <figure className="mt-3 flex flex-col gap-1">
      {/* Rótulo do deputado sobre o gráfico, alinhado para não sair do cartão nas pontas. */}
      <div className="relative h-5 text-xs font-semibold text-serie-1">
        <span
          className={`absolute whitespace-nowrap tabular-nums ${posValor > 70 ? "-translate-x-full" : posValor < 30 ? "" : "-translate-x-1/2"}`}
          style={{ left: `${posValor}%` }}
        >
          Este deputado: {formatar(valor)}
        </span>
      </div>
      <div className="relative h-24" role="img" aria-label={`Distribuição dos ${numero(ordenados.length)} ${unidade}; este deputado em ${formatar(valor)}, maior que ${percentual(abaixo * 100, 0)} deles.`}>
        <svg viewBox="0 0 100 40" preserveAspectRatio="none" className="absolute inset-0 h-full w-full" aria-hidden="true">
          <path d={caminho(lo, hi)} className="fill-slate-300/60 dark:fill-slate-600/50" />
          <path d={caminho(q1, q3)} className="fill-serie-1/30" />
          <path d={linha} fill="none" className="stroke-slate-500 dark:stroke-slate-400" strokeWidth={1.5} vectorEffect="non-scaling-stroke" />
        </svg>
        <span className="absolute inset-y-0 border-l-2 border-dashed border-slate-700 dark:border-slate-200" style={{ left: `${X(med)}%` }} aria-hidden="true" />
        <span className="absolute inset-y-0 w-0.5 -translate-x-1/2 bg-serie-1" style={{ left: `${posValor}%` }} aria-hidden="true" />
      </div>
      <div className="relative h-4 border-t border-slate-300 dark:border-slate-600" aria-hidden="true">
        {ticks.map((t, i) => (
          <span
            key={t}
            className={`suave absolute pt-0.5 text-[10px] whitespace-nowrap tabular-nums ${i === 0 ? "" : X(t) > 95 ? "-translate-x-full" : "-translate-x-1/2"}`}
            style={{ left: `${X(t)}%` }}
          >
            {formatarEixo(t)}
          </span>
        ))}
      </div>
      <ul className="suave mt-1 flex flex-wrap gap-x-4 gap-y-1 text-[11px]">
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-2.5 w-3 rounded-sm bg-serie-1/30" aria-hidden="true" /> metade central: {formatar(q1)} a {formatar(q3)}
        </li>
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-3 border-l-2 border-dashed border-slate-700 dark:border-slate-200" aria-hidden="true" /> mediana: {formatar(med)}
        </li>
      </ul>
      <figcaption className="mt-2 flex flex-col gap-1">
        <p className="text-xs leading-relaxed">
          Maior que {percentual(abaixo * 100, 0)} dos {numero(ordenados.length)} {unidade}. A metade central vai de {formatar(q1)} a{" "}
          {formatar(q3)}; este deputado está {situacao}.{comparacaoExtra ? ` ${comparacaoExtra}` : ""}
        </p>
        <p className="suave text-[11px] leading-relaxed">
          A curva é a densidade estimada a partir dos valores de todos os {unidade} (não uma curva normal: os valores são
          assimétricos e têm teto).
        </p>
      </figcaption>
    </figure>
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

// ---------------------------------------------------------------- histograma

/** Maior largura "redonda" (1, 2, 2,5 ou 5 × 10^n) que não passa de alvo. */
function larguraRedonda(alvo: number): number {
  const potencia = 10 ** Math.floor(Math.log10(alvo));
  return [5, 2.5, 2, 1].map((m) => m * potencia).find((l) => l <= alvo) ?? potencia;
}

/**
 * Quantos itens caem em cada faixa de valor (faixas de largura igual, a partir de zero), com a contagem escrita em
 * cada coluna e o início das faixas no eixo. Responde "como os valores se distribuem".
 */
export function Histograma({
  valores,
  formatarFaixa,
  unidade,
  faixas = 12,
}: {
  valores: readonly number[];
  /** Texto curto do limite de uma faixa no eixo (ex.: "400 mil"). */
  formatarFaixa: (v: number) => string;
  /** O que cada item é, no plural (ex.: "deputados"). */
  unidade: string;
  faixas?: number;
}) {
  if (valores.length === 0) return null;
  const max = Math.max(...valores);
  const largura = larguraRedonda(Math.max(max, 1) / faixas);
  const n = Math.max(1, Math.ceil((max + 1e-9) / largura));
  const contagens = Array.from({ length: n }, () => 0);
  for (const v of valores) contagens[Math.min(n - 1, Math.floor(v / largura))]++;
  const maior = Math.max(...contagens);
  return (
    <figure className="flex flex-col gap-1">
      <div className="flex h-36 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600">
        {contagens.map((c, i) => (
          <div
            key={i}
            className="flex h-full flex-1 flex-col items-center justify-end gap-0.5"
            title={`${formatarFaixa(i * largura)} a ${formatarFaixa((i + 1) * largura)}: ${numero(c)} ${unidade}`}
          >
            {c > 0 && <span className="text-[10px] font-medium tabular-nums">{numero(c)}</span>}
            <span className="w-full rounded-t-sm bg-serie-1/70" style={{ height: `${(c / maior) * 100}%` }} />
          </div>
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {contagens.map((_, i) => (
          <span key={i} className="suave flex-1 text-center text-[10px] whitespace-nowrap tabular-nums">
            {i % 2 === 0 ? formatarFaixa(i * largura) : ""}
          </span>
        ))}
      </div>
      <figcaption className="suave text-[11px]">
        Cada coluna é uma faixa de {formatarFaixa(largura)}; o número em cima é a quantidade de {unidade} na faixa. O eixo
        mostra o início das faixas.
      </figcaption>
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

// ---------------------------------------------------------------- gasto por mês

const INICIAIS_MESES = ["J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"];

/**
 * Gasto de cada mês em colunas (do zero ao maior mês), com a inicial do mês embaixo e o valor na dica; acima, a
 * média dos meses com gasto e o maior mês, escritos.
 */
export function GastoPorMes({ valores, ano, formatar }: { valores: readonly number[]; ano: number; formatar: (v: number) => string }) {
  const max = Math.max(...valores);
  if (!(max > 0)) return null;
  const comGasto = valores.filter((v) => v > 0);
  const media = comGasto.reduce((s, v) => s + v, 0) / comGasto.length;
  const maior = valores.indexOf(max);
  return (
    <figure className="flex flex-col gap-1.5">
      <figcaption className="flex flex-wrap justify-between gap-x-3 text-[11px]">
        <span className="font-medium">Gasto por mês em {ano}</span>
        <span className="suave tabular-nums">
          média {formatar(media)} · maior {MESES_COMPLETOS[maior].slice(0, 3).toLowerCase()}, {formatar(max)}
        </span>
      </figcaption>
      <div
        className="flex h-12 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600"
        role="img"
        aria-label={valores.map((v, i) => `${MESES_COMPLETOS[i]}: ${formatar(v)}`).join("; ")}
      >
        {valores.map((v, i) => (
          <span
            key={i}
            className={`flex-1 rounded-t-sm ${i === maior ? "bg-serie-1" : "bg-serie-1/55"}`}
            style={{ height: `${(v / max) * 100}%` }}
            title={`${MESES_COMPLETOS[i]} de ${ano}: ${formatar(v)}`}
          />
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {INICIAIS_MESES.map((l, i) => (
          <span key={i} className="suave flex-1 text-center text-[10px]">
            {l}
          </span>
        ))}
      </div>
    </figure>
  );
}
