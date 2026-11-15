import { useMemo, useRef, useState, type PointerEvent } from "react";
import { Link, useNavigate } from "react-router";
import { decimal, fracao, nomeDeputado, numero, partidoUf } from "~/lib/formato";
import type { MapaProximidade } from "~/types/analises";

/*
 * Mapa de proximidade de voto: dispersão com eixos em escala, grupos por forma e cor, legenda que
 * liga e desliga grupos e hover pelo ponto mais próximo (os pontos são pequenos e muitos).
 */

type PontoMapa = MapaProximidade["pontos"][number];
type PontoTela = PontoMapa & { px: number; py: number };

/** Até 3 grupos: acima disso as cores deixam de ser distinguíveis numa dispersão (validado em todos os pares). */
export const GRUPOS = [
  { nome: "Grupo 1", forma: "circulo", preenchimento: "fill-grupo-1", fundo: "bg-grupo-1" },
  { nome: "Grupo 2", forma: "quadrado", preenchimento: "fill-grupo-2", fundo: "bg-grupo-2" },
  { nome: "Grupo 3", forma: "triangulo", preenchimento: "fill-grupo-3", fundo: "bg-grupo-3" },
] as const;

const L = 1000;
const A = 660;
const ESQ = 48;
const DIR = 16;
const TOPO = 16;
const BASE = 32;
/** Distância máxima (em unidades do SVG) para o hover achar um ponto. */
const ALCANCE = 24;
/** Partidos com menos membros no mapa não ganham rótulo (o rótulo ficaria em cima de poucos pontos). */
const MINIMO_ROTULO = 6;

export type Destaque = (p: PontoMapa) => boolean;

export function MapaDispersao({
  mapa,
  agrupamento,
  ocultos,
  destacado,
  siglas,
}: {
  mapa: MapaProximidade;
  /** Posição em `mapa.agrupamentos`, ou null para não colorir. */
  agrupamento: number | null;
  ocultos: ReadonlySet<number>;
  /** Filtro de destaque (partido, nome); null quando não há filtro. */
  destacado: Destaque | null;
  siglas: boolean;
}) {
  const navigate = useNavigate();
  const svg = useRef<SVGSVGElement>(null);
  const [foco, setFoco] = useState<PontoTela | null>(null);
  const { pontos, eixoX, eixoY, rotulos } = useMemo(() => projetar(mapa.pontos), [mapa.pontos]);
  const grupoDe = (p: PontoMapa) => (agrupamento == null ? null : p.grupos[agrupamento]);
  const visivel = (p: PontoMapa) => {
    const g = grupoDe(p);
    return g == null || !ocultos.has(g);
  };

  function aoMover(e: PointerEvent<SVGSVGElement>) {
    const matriz = svg.current?.getScreenCTM();
    if (!matriz) return;
    const local = new DOMPoint(e.clientX, e.clientY).matrixTransform(matriz.inverse());
    let melhor: PontoTela | null = null;
    let menor = ALCANCE;
    for (const p of pontos) {
      if (!visivel(p)) continue;
      const d = Math.hypot(p.px - local.x, p.py - local.y);
      if (d < menor) {
        menor = d;
        melhor = p;
      }
    }
    // Só re-renderiza quando o ponto em foco muda: parado ou sobre espaço vazio não mexe no SVG.
    setFoco((atual) => ((melhor?.deputado.id ?? null) === (atual?.deputado.id ?? null) ? atual : melhor));
  }

  // Camada-base dos pontos: não depende do foco, então o hover não a re-renderiza (ela só muda quando os
  // filtros mudam). O ponto em foco é desenhado por cima, como uma única marca maior — assim um movimento
  // do mouse atualiza 1 nó, não os ~500. É o que elimina o travamento e o churn de memória por evento.
  const marcasBase = useMemo(
    () =>
      pontos.map((p) => {
        const g = agrupamento == null ? null : p.grupos[agrupamento];
        const ativo = (g == null || !ocultos.has(g)) && (destacado ? destacado(p) : true);
        const cor = !ativo
          ? "fill-slate-300 dark:fill-slate-700"
          : g == null
            ? "fill-slate-500 dark:fill-slate-400"
            : GRUPOS[g].preenchimento;
        return (
          <Marca
            key={p.deputado.id}
            forma={g == null ? "circulo" : GRUPOS[g].forma}
            x={p.px}
            y={p.py}
            r={destacado && ativo ? 6.5 : 5}
            className={`${cor} stroke-slate-50 dark:stroke-slate-950 ${ativo ? "" : "opacity-50"}`}
          />
        );
      }),
    [pontos, agrupamento, ocultos, destacado],
  );

  const focoMarca =
    foco &&
    (() => {
      const g = grupoDe(foco);
      const ativo = visivel(foco) && (destacado ? destacado(foco) : true);
      const cor = !ativo
        ? "fill-slate-300 dark:fill-slate-700"
        : g == null
          ? "fill-slate-500 dark:fill-slate-400"
          : GRUPOS[g].preenchimento;
      return <Marca forma={g == null ? "circulo" : GRUPOS[g].forma} x={foco.px} y={foco.py} r={8} className={`${cor} stroke-slate-50 dark:stroke-slate-950`} />;
    })();

  const descricao =
    `Dispersão com ${numero(mapa.deputados)} deputados e ${numero(mapa.votacoes)} votações. ` +
    `Eixo 1 mostra ${fracao(mapa.varianciaX)} da variação; eixo 2, ${fracao(mapa.varianciaY)}. ` +
    "A tabela abaixo traz os mesmos dados em texto.";

  return (
    // A altura acompanha a largura (escala igual nos dois eixos); a largura é limitada para o gráfico caber na
    // tela junto com os filtros acima dele.
    <div className="relative mx-auto" style={{ width: `min(100%, calc((100svh - 15rem) * ${L / A}))` }}>
      <svg
        ref={svg}
        viewBox={`0 0 ${L} ${A}`}
        className="h-auto w-full touch-none rounded-lg bg-slate-50 select-none dark:bg-slate-950/60"
        role="img"
        aria-label={descricao}
        onPointerMove={aoMover}
        onPointerLeave={() => setFoco(null)}
        onClick={() => foco && navigate(`/deputados/${foco.deputado.id}`)}
        style={{ cursor: foco ? "pointer" : "default" }}
      >
        <Grade eixoX={eixoX} eixoY={eixoY} />

        {marcasBase}
        {focoMarca}

        <EixosCentrais eixoX={eixoX} eixoY={eixoY} varianciaX={mapa.varianciaX} varianciaY={mapa.varianciaY} />

        {siglas &&
          rotulos.map((r) => (
            <text
              key={r.partido}
              x={r.x}
              y={r.y}
              textAnchor="middle"
              dominantBaseline="middle"
              className="pointer-events-none fill-slate-900 text-[15px] font-semibold dark:fill-slate-100"
              style={{ paintOrder: "stroke", stroke: "var(--halo)", strokeWidth: 4 }}
            >
              {r.partido}
            </text>
          ))}
      </svg>

      {foco && (
        <div
          className="pointer-events-none absolute z-10 w-60 -translate-x-1/2 -translate-y-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm shadow-lg dark:border-slate-700 dark:bg-slate-900"
          style={{ left: `${(foco.px / L) * 100}%`, top: `calc(${(foco.py / A) * 100}% - 12px)` }}
        >
          <div className="font-semibold">{nomeDeputado(foco.deputado)}</div>
          <div className="suave text-xs">{partidoUf(foco.deputado) || "Partido não informado"}</div>
          <dl className="mt-1 grid grid-cols-[auto_1fr] gap-x-2 text-xs tabular-nums">
            {grupoDe(foco) != null && (
              <>
                <dt className="suave">Grupo</dt>
                <dd>{GRUPOS[grupoDe(foco)!].nome}</dd>
              </>
            )}
            <dt className="suave">Votações</dt>
            <dd>{numero(foco.votacoes)}</dd>
            <dt className="suave">Eixo 1</dt>
            <dd>{decimal(foco.x, 2)}</dd>
            <dt className="suave">Eixo 2</dt>
            <dd>{decimal(foco.y, 2)}</dd>
          </dl>
        </div>
      )}
    </div>
  );
}

/** Legenda dos grupos; cada item liga e desliga o grupo no mapa. */
export function LegendaGrupos({
  agrupamento,
  ocultos,
  alternar,
}: {
  agrupamento: MapaProximidade["agrupamentos"][number];
  ocultos: ReadonlySet<number>;
  alternar: (grupo: number) => void;
}) {
  return (
    <ul className="flex flex-wrap gap-2 text-sm" aria-label="Grupos (clique para mostrar ou esconder)">
      {agrupamento.grupos.map((g) => {
        const def = GRUPOS[g.indice];
        const ligado = !ocultos.has(g.indice);
        return (
          <li key={g.indice}>
            <button
              type="button"
              aria-pressed={ligado}
              onClick={() => alternar(g.indice)}
              className={`chip gap-2 py-1 ${ligado ? "" : "opacity-50 line-through"}`}
            >
              <svg viewBox="0 0 16 16" className="size-3.5" aria-hidden="true">
                <Marca forma={def.forma} x={8} y={8} r={6} className={def.preenchimento} />
              </svg>
              {def.nome}
              <span className="suave tabular-nums">{numero(g.deputados)}</span>
            </button>
          </li>
        );
      })}
    </ul>
  );
}

export function MarcaGrupo({ grupo }: { grupo: number }) {
  const def = GRUPOS[grupo];
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <svg viewBox="0 0 16 16" className="size-3" aria-hidden="true">
        <Marca forma={def.forma} x={8} y={8} r={6} className={def.preenchimento} />
      </svg>
      {def.nome}
    </span>
  );
}

function Marca({
  forma,
  x,
  y,
  r,
  className,
}: {
  forma: (typeof GRUPOS)[number]["forma"];
  x: number;
  y: number;
  r: number;
  className: string;
}) {
  if (forma === "quadrado") {
    const lado = r * 1.7;
    return <rect x={x - lado / 2} y={y - lado / 2} width={lado} height={lado} rx={1} className={className} strokeWidth={1.5} />;
  }
  if (forma === "triangulo") {
    const h = r * 2.1;
    const pontos = `${x},${y - h * 0.6} ${x + h * 0.55},${y + h * 0.4} ${x - h * 0.55},${y + h * 0.4}`;
    return <polygon points={pontos} className={className} strokeWidth={1.5} strokeLinejoin="round" />;
  }
  return <circle cx={x} cy={y} r={r} className={className} strokeWidth={1.5} />;
}

type Eixo = { min: number; max: number; marcas: number[]; para: (v: number) => number };

/** Grade e valores nas bordas, por baixo dos pontos. */
function Grade({ eixoX, eixoY }: { eixoX: Eixo; eixoY: Eixo }) {
  const x0 = eixoX.para(eixoX.min);
  const x1 = eixoX.para(eixoX.max);
  const y0 = eixoY.para(eixoY.min);
  const y1 = eixoY.para(eixoY.max);
  return (
    <g aria-hidden="true" className="text-[13px]">
      <rect x={x0} y={y1} width={x1 - x0} height={y0 - y1} className="fill-none stroke-slate-300 dark:stroke-slate-700" />
      {eixoX.marcas.map((m) => (
        <g key={`x${m}`}>
          {m !== 0 && <line x1={eixoX.para(m)} x2={eixoX.para(m)} y1={y0} y2={y1} className="stroke-slate-200 dark:stroke-slate-800" />}
          <text x={eixoX.para(m)} y={y0 + 18} textAnchor="middle" className="fill-slate-500 tabular-nums dark:fill-slate-400">
            {decimal(m, 1)}
          </text>
        </g>
      ))}
      {eixoY.marcas.map((m) => (
        <g key={`y${m}`}>
          {m !== 0 && <line x1={x0} x2={x1} y1={eixoY.para(m)} y2={eixoY.para(m)} className="stroke-slate-200 dark:stroke-slate-800" />}
          <text x={x0 - 8} y={eixoY.para(m)} textAnchor="end" dominantBaseline="middle" className="fill-slate-500 tabular-nums dark:fill-slate-400">
            {decimal(m, 1)}
          </text>
        </g>
      ))}
    </g>
  );
}

/**
 * Eixos centrais, por cima dos pontos: cruzam na origem (0; 0), que fica no centro do gráfico, com seta
 * e nome na ponta positiva de cada um.
 */
function EixosCentrais({ eixoX, eixoY, varianciaX, varianciaY }: { eixoX: Eixo; eixoY: Eixo; varianciaX: number; varianciaY: number }) {
  const ox = eixoX.para(0);
  const oy = eixoY.para(0);
  const x0 = eixoX.para(eixoX.min);
  const x1 = eixoX.para(eixoX.max);
  const y0 = eixoY.para(eixoY.min);
  const y1 = eixoY.para(eixoY.max);
  const halo = { paintOrder: "stroke" as const, stroke: "var(--halo)", strokeWidth: 5 };
  return (
    <g aria-hidden="true" className="pointer-events-none">
      <line x1={x0} x2={x1 - 2} y1={oy} y2={oy} className="stroke-slate-600 dark:stroke-slate-300" strokeWidth={2} />
      <line x1={ox} x2={ox} y1={y0} y2={y1 + 2} className="stroke-slate-600 dark:stroke-slate-300" strokeWidth={2} />
      <polygon points={`${x1},${oy} ${x1 - 11},${oy - 6} ${x1 - 11},${oy + 6}`} className="fill-slate-600 dark:fill-slate-300" />
      <polygon points={`${ox},${y1} ${ox - 6},${y1 + 11} ${ox + 6},${y1 + 11}`} className="fill-slate-600 dark:fill-slate-300" />
      <text x={x1 - 14} y={oy + 24} textAnchor="end" className="fill-slate-900 text-[15px] font-semibold dark:fill-slate-100" style={halo}>
        Eixo 1 · {fracao(varianciaX)} da variação
      </text>
      <text x={ox + 12} y={y1 + 16} className="fill-slate-900 text-[15px] font-semibold dark:fill-slate-100" style={halo}>
        Eixo 2 · {fracao(varianciaY)} da variação
      </text>
    </g>
  );
}

/** Leva as coordenadas para o SVG com a mesma escala nos dois eixos (não distorce distâncias). */
function projetar(brutos: readonly PontoMapa[]) {
  const xs = brutos.map((p) => p.x);
  const ys = brutos.map((p) => p.y);
  const passo = 0.1;
  // Faixa simétrica em cada eixo: a origem (0; 0) fica no centro do gráfico.
  const limite = (v: number[]) => Math.max(passo, Math.ceil(Math.max(...v.map(Math.abs)) / passo - 1e-9) * passo);
  const [maxX, maxY] = [limite(xs), limite(ys)];
  const [minX, minY] = [-maxX, -maxY];
  const larguraUtil = L - ESQ - DIR;
  const alturaUtil = A - TOPO - BASE;
  const escala = Math.min(larguraUtil / (maxX - minX || 1), alturaUtil / (maxY - minY || 1));
  const sobraX = (larguraUtil - (maxX - minX) * escala) / 2;
  const sobraY = (alturaUtil - (maxY - minY) * escala) / 2;
  const paraX = (v: number) => ESQ + sobraX + (v - minX) * escala;
  const paraY = (v: number) => A - BASE - sobraY - (v - minY) * escala;
  const marcas = (min: number, max: number) => {
    const lista: number[] = [];
    for (let v = min; v <= max + 1e-9; v += passo) lista.push(Math.round(v * 10) / 10);
    return lista;
  };

  const pontos: PontoTela[] = brutos.map((p) => ({ ...p, px: paraX(p.x), py: paraY(p.y) }));
  const grupos = new Map<string, PontoTela[]>();
  for (const p of pontos) {
    if (!p.deputado.partido) continue;
    grupos.set(p.deputado.partido, [...(grupos.get(p.deputado.partido) ?? []), p]);
  }
  const rotulos = afastarRotulos(
    [...grupos.entries()]
      .filter(([, lista]) => lista.length >= MINIMO_ROTULO)
      .map(([sigla, lista]) => ({
        partido: sigla,
        x: lista.reduce((s, p) => s + p.px, 0) / lista.length,
        y: lista.reduce((s, p) => s + p.py, 0) / lista.length,
      })),
  );
  return {
    pontos,
    rotulos,
    eixoX: { min: minX, max: maxX, marcas: marcas(minX, maxX), para: paraX },
    eixoY: { min: minY, max: maxY, marcas: marcas(minY, maxY), para: paraY },
  };
}

/**
 * Quando vários partidos votam parecido, seus centros ficam colados e as siglas se sobrepõem.
 * Afasta os rótulos uns dos outros (empurrão pelo eixo de menor sobreposição), mantendo-os perto
 * do centro real do partido.
 */
function afastarRotulos<T extends { partido: string; x: number; y: number }>(rotulos: T[]): T[] {
  const ALTURA_ROTULO = 20;
  const ajustados = rotulos.map((r) => ({ ...r, largura: r.partido.length * 8.5 + 14 }));

  for (let iteracao = 0; iteracao < 40; iteracao++) {
    let sobrepos = false;
    for (let i = 0; i < ajustados.length; i++) {
      for (let j = i + 1; j < ajustados.length; j++) {
        const a = ajustados[i];
        const b = ajustados[j];
        const dx = b.x - a.x;
        const dy = b.y - a.y;
        const sobreposX = (a.largura + b.largura) / 2 - Math.abs(dx);
        const sobreposY = ALTURA_ROTULO - Math.abs(dy);
        if (sobreposX <= 0 || sobreposY <= 0) continue;
        sobrepos = true;
        if (sobreposX < sobreposY) {
          const deslocamento = sobreposX / 2 + 0.5;
          const sinal = dx < 0 ? -1 : 1;
          a.x -= deslocamento * sinal;
          b.x += deslocamento * sinal;
        } else {
          const deslocamento = sobreposY / 2 + 0.5;
          const sinal = dy < 0 ? -1 : 1;
          a.y -= deslocamento * sinal;
          b.y += deslocamento * sinal;
        }
      }
    }
    if (!sobrepos) break;
  }
  for (const r of ajustados) {
    r.x = Math.min(L - DIR - 20, Math.max(ESQ + 20, r.x));
    r.y = Math.min(A - BASE - 10, Math.max(TOPO + 10, r.y));
  }
  return ajustados;
}

/** Leitura da silhueta pela referência de Kaufman e Rousseeuw. */
export function leituraSilhueta(v: number) {
  if (v > 0.7) return "estrutura forte";
  if (v > 0.5) return "estrutura razoável";
  if (v > 0.25) return "estrutura fraca";
  return "sem estrutura relevante";
}

/** Grupos de um agrupamento: tamanho, concordância interna e com os outros grupos, deputado central e partidos. */
export function TabelaGrupos({ mapa, agrupamento }: { mapa: MapaProximidade; agrupamento: number }) {
  const a = mapa.agrupamentos[agrupamento];
  const partidosPorGrupo = a.grupos.map((g) => {
    const contagem = new Map<string, number>();
    for (const p of mapa.pontos) {
      if (p.grupos[agrupamento] !== g.indice) continue;
      const sigla = p.deputado.partido ?? "não informado";
      contagem.set(sigla, (contagem.get(sigla) ?? 0) + 1);
    }
    return [...contagem.entries()].sort((x, y) => y[1] - x[1]);
  });
  const nomeMedoide = (id: number) => mapa.pontos.find((p) => p.deputado.id === id)?.deputado;

  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm font-stretch-semi-condensed">
        <thead>
          <tr className="suave border-b border-slate-200 text-left align-bottom dark:border-slate-700">
            <th className="py-2 pr-3 font-medium">Grupo</th>
            <th className="py-2 pr-3 text-right font-medium">Deputados</th>
            {a.grupos.map((g) => (
              <th key={g.indice} className="py-2 pr-3 text-right font-medium">
                Concordância com o {GRUPOS[g.indice].nome.toLowerCase()}
              </th>
            ))}
            <th className="py-2 pr-3 font-medium">Deputado central</th>
            <th className="py-2 font-medium">Partidos com mais membros no grupo</th>
          </tr>
        </thead>
        <tbody>
          {a.grupos.map((g, i) => {
            const central = nomeMedoide(g.medoide.id) ?? g.medoide;
            return (
              <tr key={g.indice} className="border-b border-slate-200 align-top last:border-0 dark:border-slate-700">
                <td className="py-2 pr-3">
                  <MarcaGrupo grupo={g.indice} />
                </td>
                <td className="py-2 pr-3 text-right tabular-nums">{numero(g.deputados)}</td>
                {g.concordancia.map((c, j) => (
                  <td key={j} className={`py-2 pr-3 text-right tabular-nums ${i === j ? "font-semibold" : ""}`}>
                    {fracao(c)}
                    {i === j && <span className="suave block text-xs font-normal">interna</span>}
                  </td>
                ))}
                <td className="py-2 pr-3">
                  <Link to={`/deputados/${central.id}`} className="link">
                    {nomeDeputado(central)}
                  </Link>
                  <span className="suave block text-xs">{partidoUf(central)}</span>
                </td>
                <td className="py-2 text-xs">
                  {partidosPorGrupo[i]
                    .slice(0, 5)
                    .map(([sigla, n]) => `${sigla} ${numero(n)}`)
                    .join(" · ")}
                  {partidosPorGrupo[i].length > 5 && <span className="suave"> · +{partidosPorGrupo[i].length - 5} partidos</span>}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/** Partidos: concordância interna, posição média nos eixos e como os deputados se distribuem nos grupos. */
export function TabelaPartidos({ mapa, agrupamento }: { mapa: MapaProximidade; agrupamento: number | null }) {
  const linhas = mapa.partidos.map((pt) => {
    const membros = mapa.pontos.filter((p) => (p.deputado.partido ?? "Partido não informado") === pt.partido);
    const media = (f: (p: PontoMapa) => number) => (membros.length ? membros.reduce((s, p) => s + f(p), 0) / membros.length : null);
    const porGrupo =
      agrupamento == null
        ? []
        : mapa.agrupamentos[agrupamento].grupos.map((g) => membros.filter((p) => p.grupos[agrupamento] === g.indice).length);
    return { ...pt, x: media((p) => p.x), y: media((p) => p.y), porGrupo };
  });

  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm font-stretch-semi-condensed">
        <thead>
          <tr className="suave border-b border-slate-200 text-left align-bottom dark:border-slate-700">
            <th className="py-2 pr-3 font-medium">Partido</th>
            <th className="py-2 pr-3 text-right font-medium">Deputados no mapa</th>
            <th className="py-2 pr-3 text-right font-medium">Concordância interna</th>
            <th className="py-2 pr-3 text-right font-medium">Média no eixo 1</th>
            <th className="py-2 pr-3 text-right font-medium">Média no eixo 2</th>
            {agrupamento != null && <th className="py-2 font-medium">Deputados por grupo</th>}
          </tr>
        </thead>
        <tbody>
          {linhas.map((l) => (
            <tr key={l.partido} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
              <td className="py-1.5 pr-3 font-medium">{l.partido}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{numero(l.deputados)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{fracao(l.concordanciaInterna)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{decimal(l.x, 2)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{decimal(l.y, 2)}</td>
              {agrupamento != null && (
                <td className="py-1.5">
                  <DistribuicaoGrupos contagens={l.porGrupo} />
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

/** Barra empilhada curta com a contagem de cada grupo em texto (a cor nunca vem sozinha). */
function DistribuicaoGrupos({ contagens }: { contagens: readonly number[] }) {
  const total = contagens.reduce((s, n) => s + n, 0) || 1;
  return (
    <div className="flex items-center gap-2">
      <div className="flex h-2.5 w-28 shrink-0 gap-px overflow-hidden rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
        {contagens.map((n, g) => (n > 0 ? <span key={g} className={GRUPOS[g].fundo} style={{ width: `${(n / total) * 100}%` }} /> : null))}
      </div>
      <span className="suave text-xs whitespace-nowrap tabular-nums">
        {contagens.map((n, g) => `${g + 1}: ${numero(n)}`).join(" · ")}
      </span>
    </div>
  );
}
