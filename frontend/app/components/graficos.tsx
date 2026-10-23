import type { ReactNode } from "react";
import { Link } from "react-router";
import { MESES, MESES_COMPLETOS } from "~/lib/formato";

/*
 * Gráficos simples em HTML/SVG, renderizados no servidor e sem biblioteca. Todo gráfico traz os valores
 * em texto (rótulo visível ou texto para leitores de tela), para não depender só de cor ou de tamanho.
 */

export type Barra = { chave: string | number; rotulo: ReactNode; valor: number; texto: string; href?: string; detalhe?: ReactNode };

/** Ranking em barras horizontais. */
export function BarrasHorizontais({
  barras,
  cor = "bg-destaque-500/80 dark:bg-destaque-400/70",
  rotuloLargo = false,
}: {
  barras: readonly Barra[];
  cor?: string;
  rotuloLargo?: boolean;
}) {
  const maximo = Math.max(...barras.map((b) => b.valor), 0) || 1;
  return (
    <ol className="space-y-2">
      {barras.map((b) => {
        const largura = Math.max(0.5, (Math.max(b.valor, 0) / maximo) * 100);
        const rotulo = b.href ? (
          <Link to={b.href} className="hover:underline">
            {b.rotulo}
          </Link>
        ) : (
          b.rotulo
        );
        return (
          <li key={b.chave} className={`grid items-center gap-x-3 gap-y-1 text-sm ${rotuloLargo ? "sm:grid-cols-[minmax(0,22rem)_1fr]" : "sm:grid-cols-[minmax(0,11rem)_1fr]"}`}>
            {/* O rótulo quebra em até duas linhas em vez de ser cortado (categorias da cota têm nomes longos e parecidos). */}
            <div className="line-clamp-2 min-w-0 leading-snug" title={typeof b.rotulo === "string" ? b.rotulo : undefined}>
              {rotulo}
              {b.detalhe && <span className="suave ml-1 text-xs">{b.detalhe}</span>}
            </div>
            <div className="flex items-center gap-2">
              <div className="h-4 flex-1 rounded-sm bg-slate-100 dark:bg-slate-800">
                <div className={`h-full rounded-sm ${cor}`} style={{ width: `${largura}%` }} />
              </div>
              <span className="w-28 shrink-0 text-right text-xs font-medium tabular-nums">{b.texto}</span>
            </div>
          </li>
        );
      })}
    </ol>
  );
}

/**
 * Colunas por mês (jan–dez), com o valor escrito sobre cada coluna (formatarCurto). Meses sem valor ficam vazios.
 * Com hrefMes, cada mês é um link (ex.: filtrar a página pelo mês); mesDestacado esmaece os demais.
 */
export function ColunasMensais({
  serie,
  formatar,
  formatarEixo = formatar,
  formatarCurto,
  mesDestacado,
  hrefMes,
}: {
  serie: readonly { mes: number; total: number }[];
  formatar: (v: number) => string;
  formatarEixo?: (v: number) => string;
  /** Valor curto escrito sobre cada coluna; sem ele, só na dica. */
  formatarCurto?: (v: number) => string;
  mesDestacado?: number | null;
  hrefMes?: (mes: number) => string;
}) {
  const porMes = new Map(serie.map((s) => [s.mes, s.total]));
  // Com os valores escritos, o topo do eixo sobe 12% para caber o rótulo da coluna mais alta e é arredondado para cima
  // (meia potência de 10), para o eixo mostrar valores redondos.
  const bruto = (Math.max(...serie.map((s) => s.total), 0) || 1) / (formatarCurto ? 0.88 : 1);
  const passo = 10 ** Math.floor(Math.log10(bruto)) / 2;
  const maximo = formatarCurto ? Math.ceil(bruto / passo) * passo : bruto;
  return (
    <figure className="flex gap-2">
      <div className="suave flex flex-col pb-5 text-right text-[11px] tabular-nums" aria-hidden="true">
        <div className="flex h-44 flex-col justify-between">
          <span className="-translate-y-1/2">{formatarEixo(maximo)}</span>
          <span>{formatarEixo(maximo / 2)}</span>
          <span className="translate-y-1/2">0</span>
        </div>
      </div>
      <ol className="flex flex-1 gap-1 sm:gap-2">
        {MESES.map((nome, i) => {
          const valor = porMes.get(i + 1);
          const altura = valor ? Math.max(1, (valor / maximo) * 100) : 0;
          const destaque = mesDestacado == null || mesDestacado === i + 1;
          const coluna = (
            <>
              <span className="sr-only">
                {MESES_COMPLETOS[i]}: {valor != null ? formatar(valor) : "sem lançamentos"}
              </span>
              <div className="flex h-44 flex-col items-stretch justify-end border-b border-slate-300 bg-[linear-gradient(to_bottom,var(--color-slate-200)_1px,transparent_1px)] bg-[length:100%_50%] dark:border-slate-600 dark:bg-[linear-gradient(to_bottom,var(--color-slate-800)_1px,transparent_1px)]">
                {formatarCurto && valor != null && valor > 0 && (
                  <span className={`pb-0.5 text-center text-[10px] font-medium whitespace-nowrap tabular-nums ${destaque ? "" : "suave"}`} aria-hidden="true">
                    {formatarCurto(valor)}
                  </span>
                )}
                <div
                  className={`w-full rounded-t-sm ${destaque ? "bg-destaque-500/85 group-hover:bg-destaque-600 dark:bg-destaque-400/80" : "bg-slate-300 dark:bg-slate-700"}`}
                  style={{ height: `${altura}%` }}
                />
              </div>
              <span className={`h-5 pt-1 text-center text-[11px] ${mesDestacado === i + 1 ? "font-semibold" : "suave"}`} aria-hidden="true">
                {nome}
              </span>
            </>
          );
          return (
            <li key={nome} className="group flex min-w-0 flex-1 flex-col" title={valor != null ? `${MESES_COMPLETOS[i]}: ${formatar(valor)}` : undefined}>
              {hrefMes ? (
                <Link to={hrefMes(i + 1)} preventScrollReset className="flex flex-col" aria-current={mesDestacado === i + 1 ? "true" : undefined}>
                  {coluna}
                </Link>
              ) : (
                coluna
              )}
            </li>
          );
        })}
      </ol>
    </figure>
  );
}

/** Linha simples ao longo do tempo (ex.: tamanho da bancada mês a mês). */
export function LinhaSerie({
  pontos,
  formatar,
  rotuloX,
}: {
  pontos: readonly { x: string; y: number }[];
  formatar: (v: number) => string;
  rotuloX: (x: string) => string;
}) {
  if (pontos.length < 2) return null;
  const ys = pontos.map((p) => p.y);
  const min = Math.min(...ys);
  const max = Math.max(...ys);
  const folga = Math.max(1, Math.round((max - min) * 0.15));
  const baixo = Math.max(0, min - folga);
  const alto = max + folga;
  const L = 600;
  const A = 160;
  const px = (i: number) => (i / (pontos.length - 1)) * L;
  const py = (v: number) => A - ((v - baixo) / (alto - baixo || 1)) * A;
  const caminho = pontos.map((p, i) => `${i === 0 ? "M" : "L"}${px(i).toFixed(1)},${py(p.y).toFixed(1)}`).join(" ");

  return (
    <figure>
      <div className="flex gap-2">
        <div className="suave flex h-40 flex-col justify-between text-right text-[11px] tabular-nums" aria-hidden="true">
          <span>{formatar(alto)}</span>
          <span>{formatar(baixo)}</span>
        </div>
        <svg viewBox={`0 0 ${L} ${A}`} preserveAspectRatio="none" className="h-40 w-full overflow-visible" role="img" aria-label={`De ${formatar(pontos[0].y)} em ${rotuloX(pontos[0].x)} a ${formatar(pontos[pontos.length - 1].y)} em ${rotuloX(pontos[pontos.length - 1].x)}; mínimo ${formatar(min)}, máximo ${formatar(max)}.`}>
          <line x1="0" x2={L} y1={A} y2={A} className="stroke-slate-200 dark:stroke-slate-700" vectorEffect="non-scaling-stroke" />
          <path d={caminho} fill="none" className="stroke-destaque-600 dark:stroke-destaque-400" strokeWidth="2" vectorEffect="non-scaling-stroke" strokeLinejoin="round" />
        </svg>
      </div>
      <div className="suave mt-1 flex justify-between pl-8 text-[11px]" aria-hidden="true">
        <span>{rotuloX(pontos[0].x)}</span>
        <span>{rotuloX(pontos[pontos.length - 1].x)}</span>
      </div>
    </figure>
  );
}

export type Fatia = { chave: string; rotulo: string; valor: number; cor: string };

/** Barra empilhada com legenda e valores em texto (ex.: placar Sim/Não/Abstenção/Obstrução). */
export function BarraEmpilhada({ fatias, formatar = String, altura = "h-3" }: { fatias: readonly Fatia[]; formatar?: (v: number) => string; altura?: string }) {
  const total = fatias.reduce((s, f) => s + f.valor, 0);
  return (
    <div>
      {/* Segmentos separados por um vão de 2px, para que cores vizinhas não se fundam. */}
      <div className={`flex w-full gap-0.5 overflow-hidden rounded-full ${total === 0 ? "bg-slate-100 dark:bg-slate-800" : ""} ${altura}`} aria-hidden="true">
        {fatias.map((f) =>
          f.valor > 0 ? <div key={f.chave} className={`basis-0 ${f.cor}`} style={{ flexGrow: f.valor }} title={`${f.rotulo}: ${formatar(f.valor)}`} /> : null,
        )}
      </div>
      <Legenda itens={fatias.map((f) => ({ cor: f.cor, rotulo: `${f.rotulo}: ${formatar(f.valor)}` }))} className="mt-2" />
    </div>
  );
}

export function Legenda({ itens, className = "" }: { itens: readonly { cor: string; rotulo: ReactNode }[]; className?: string }) {
  return (
    <ul className={`flex flex-wrap gap-x-4 gap-y-1 text-xs ${className}`}>
      {itens.map((i, n) => (
        <li key={n} className="flex items-center gap-1.5">
          <span className={`inline-block size-2.5 rounded-sm ${i.cor}`} aria-hidden="true" />
          {i.rotulo}
        </li>
      ))}
    </ul>
  );
}

/** Legenda de uma escala sequencial (ex.: mapa de calor): faixa de cor com os valores das pontas e do meio. */
export function EscalaSequencial({
  rotulo,
  min,
  max,
  cor,
  formatar,
}: {
  rotulo: ReactNode;
  min: number;
  max: number;
  /** Cor para um valor da escala. */
  cor: (v: number) => string;
  formatar: (v: number) => string;
}) {
  const passos = Array.from({ length: 9 }, (_, i) => min + ((max - min) * i) / 8);
  return (
    <figure className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
      <figcaption className="font-medium">{rotulo}</figcaption>
      <div className="w-48">
        <div className="flex h-3 overflow-hidden rounded-sm" aria-hidden="true">
          {passos.map((v) => (
            <span key={v} className="flex-1" style={{ backgroundColor: cor(v) }} />
          ))}
        </div>
        <div className="suave mt-0.5 flex justify-between tabular-nums">
          <span>{formatar(min)}</span>
          <span>{formatar((min + max) / 2)}</span>
          <span>{formatar(max)}</span>
        </div>
      </div>
    </figure>
  );
}

/** Índice de 0 a 1 (ex.: coesão) como barra curta com o valor ao lado. */
export function BarraIndice({ valor, texto }: { valor: number | null; texto: string }) {
  return (
    <div className="flex items-center justify-end gap-2">
      <div className="h-2 w-20 rounded-full bg-slate-100 dark:bg-slate-800" aria-hidden="true">
        {valor != null && <div className="h-full rounded-full bg-slate-500 dark:bg-slate-400" style={{ width: `${Math.max(2, valor * 100)}%` }} />}
      </div>
      <span className="w-10 text-right tabular-nums">{texto}</span>
    </div>
  );
}

// ---------------------------------------------------------------- votos

/** Cores neutras de voto (nunca de partido), com rótulo sempre visível ao lado. */
export const COR_VOTO: Record<string, string> = {
  Sim: "bg-voto-sim",
  Não: "bg-voto-nao",
  Abstenção: "bg-voto-abstencao",
  Obstrução: "bg-voto-obstrucao",
};

export function corVoto(voto: string | null | undefined) {
  return (voto && COR_VOTO[voto]) || "bg-voto-outro";
}

export function MarcaVoto({ voto }: { voto: string | null }) {
  if (!voto) return <span className="suave">—</span>;
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <span className={`inline-block size-2.5 rounded-full ${corVoto(voto)}`} aria-hidden="true" />
      {voto}
    </span>
  );
}
