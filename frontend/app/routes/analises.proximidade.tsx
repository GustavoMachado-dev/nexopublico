import { useMemo, useState } from "react";
import { Form, Link, useNavigate } from "react-router";
import type { Route } from "./+types/analises.proximidade";
import { ErroRota, Vazio } from "~/components/estados";
import { ComoCalculamos, Secao } from "~/components/ui";
import { buscarMapaProximidade } from "~/server/analises.server";
import { referencias } from "~/server/referencias.server";
import { fracao, nomeDeputado, numero, partidoUf } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { MapaProximidade } from "~/types/analises";

export async function loader({ request }: Route.LoaderArgs) {
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  const [mapa, refs] = await Promise.all([buscarMapaProximidade(request, legislatura), referencias(request)]);
  return { mapa, legislaturas: refs.legislaturas.map((l) => l.id) };
}

export const shouldRevalidate = seUrlMudou;

const L = 1000;
const A = 640;
const MARGEM = 30;
/** Partidos com menos membros no mapa não ganham rótulo (o rótulo ficaria em cima de poucos pontos). */
const MINIMO_ROTULO = 6;

type Ponto = MapaProximidade["pontos"][number] & { px: number; py: number };

export default function Proximidade({ loaderData }: Route.ComponentProps) {
  const { mapa, legislaturas } = loaderData;
  const navigate = useNavigate();
  const [partido, setPartido] = useState("");
  const [nome, setNome] = useState("");
  const [foco, setFoco] = useState<Ponto | null>(null);

  const { pontos, rotulos, partidos } = useMemo(() => projetar(mapa.pontos), [mapa.pontos]);
  const termo = nome.trim().toLocaleLowerCase("pt-BR");
  const destacado = (p: Ponto) =>
    (partido ? p.deputado.partido === partido : true) &&
    (termo.length >= 2 ? nomeDeputado(p.deputado).toLocaleLowerCase("pt-BR").includes(termo) : true);
  const filtrando = partido !== "" || termo.length >= 2;

  if (mapa.pontos.length === 0)
    return (
      <>
        <title>Mapa de proximidade de voto — NexoPúblico</title>
        <Vazio titulo="Sem votações suficientes nesta legislatura" sugestao={null} />
      </>
    );

  return (
    <div className="space-y-5">
      <title>Mapa de proximidade de voto — NexoPúblico</title>
      <Secao
        titulo="Mapa de proximidade de voto"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Cada ponto é um deputado; quem vota parecido fica perto. As siglas marcam o centro de cada partido.
            <ComoCalculamos metrica="mapaProximidade" periodo={`${mapa.legislatura}ª legislatura`} />
          </span>
        }
        acoes={
          <>
            <select value={partido} onChange={(e) => setPartido(e.target.value)} className="campo py-1.5" aria-label="Destacar partido">
              <option value="">Destacar partido</option>
              {partidos.map((p) => (
                <option key={p}>{p}</option>
              ))}
            </select>
            <input
              type="search"
              value={nome}
              onChange={(e) => setNome(e.target.value)}
              placeholder="Destacar pelo nome"
              aria-label="Destacar deputado pelo nome"
              className="campo w-44 py-1.5"
            />
            {legislaturas.length > 1 && (
              <Form method="get">
                <select
                  name="legislatura"
                  defaultValue={mapa.legislatura}
                  className="campo py-1.5"
                  aria-label="Legislatura"
                  onChange={(e) => e.currentTarget.form?.requestSubmit()}
                >
                  {legislaturas.map((l) => (
                    <option key={l} value={l}>
                      {l}ª legislatura
                    </option>
                  ))}
                </select>
              </Form>
            )}
          </>
        }
      >
        <div className="relative">
          <svg
            viewBox={`0 0 ${L} ${A}`}
            className="h-auto w-full rounded-lg bg-slate-50 dark:bg-slate-950/60"
            role="img"
            aria-label={`Mapa de proximidade com ${mapa.deputados} deputados e ${mapa.votacoes} votações. Use a lista abaixo para ver os dados em texto.`}
            onMouseLeave={() => setFoco(null)}
          >
            {pontos.map((p) => {
              const ativo = destacado(p);
              return (
                <circle
                  key={p.deputado.id}
                  cx={p.px}
                  cy={p.py}
                  r={foco?.deputado.id === p.deputado.id ? 8 : filtrando && ativo ? 6 : 4.5}
                  className={
                    filtrando
                      ? ativo
                        ? "fill-destaque-600 stroke-white dark:fill-destaque-400 dark:stroke-slate-900"
                        : "fill-slate-300 dark:fill-slate-700"
                      : "fill-slate-500/70 stroke-white dark:fill-slate-400/70 dark:stroke-slate-900"
                  }
                  strokeWidth={1}
                  style={{ cursor: "pointer" }}
                  onMouseEnter={() => setFoco(p)}
                  onClick={() => navigate(`/deputados/${p.deputado.id}`)}
                />
              );
            })}
            {rotulos.map((r) => (
              <text
                key={r.partido}
                x={r.x}
                y={r.y}
                textAnchor="middle"
                dominantBaseline="middle"
                className={`pointer-events-none text-[15px] font-semibold ${
                  partido && r.partido !== partido ? "fill-slate-400/50" : "fill-slate-900 dark:fill-slate-100"
                }`}
                style={{ paintOrder: "stroke", stroke: "var(--halo)", strokeWidth: 4 }}
              >
                {r.partido}
              </text>
            ))}
          </svg>
          {foco && (
            <div
              className="pointer-events-none absolute z-10 w-56 -translate-x-1/2 -translate-y-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm shadow-lg dark:border-slate-700 dark:bg-slate-900"
              style={{ left: `${(foco.px / L) * 100}%`, top: `calc(${(foco.py / A) * 100}% - 10px)` }}
            >
              <div className="font-semibold">{nomeDeputado(foco.deputado)}</div>
              <div className="suave text-xs">
                {partidoUf(foco.deputado)} · votou em {numero(foco.votacoes)} votações
              </div>
            </div>
          )}
        </div>

        <dl className="suave mt-4 flex flex-wrap gap-x-6 gap-y-1 text-sm">
          <div>
            <dt className="inline">Deputados no mapa: </dt>
            <dd className="inline font-medium tabular-nums">{numero(mapa.deputados)}</dd>
          </div>
          <div>
            <dt className="inline">Votações nominais do Plenário: </dt>
            <dd className="inline font-medium tabular-nums">{numero(mapa.votacoes)}</dd>
          </div>
          <div>
            <dt className="inline">Diferenças de voto que o plano consegue mostrar: </dt>
            <dd className="inline font-medium tabular-nums">{fracao(mapa.varianciaExplicada)}</dd>
          </div>
        </dl>
        <p className="suave mt-2 text-xs">
          Os eixos não têm significado próprio (não são “esquerda” e “direita”). Clique num ponto para abrir o perfil.
        </p>
      </Secao>

      <Secao titulo="Os mesmos dados em lista" descricao="Deputados por partido, com a posição no mapa.">
        <details>
          <summary className="link cursor-pointer text-sm">Mostrar a lista ({numero(pontos.length)} deputados)</summary>
          <div className="mt-3 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {partidos.map((sigla) => (
              <div key={sigla}>
                <div className="rotulo mb-1">{sigla}</div>
                <ul className="space-y-0.5">
                  {pontos
                    .filter((p) => (p.deputado.partido ?? "Sem partido") === sigla)
                    .map((p) => (
                      <li key={p.deputado.id}>
                        <Link to={`/deputados/${p.deputado.id}`} className="link">
                          {nomeDeputado(p.deputado)}
                        </Link>{" "}
                        <span className="suave text-xs tabular-nums">
                          ({p.x.toFixed(2)}; {p.y.toFixed(2)})
                        </span>
                      </li>
                    ))}
                </ul>
              </div>
            ))}
          </div>
        </details>
      </Secao>
    </div>
  );
}

/** Leva as coordenadas para o SVG (mesma escala nos dois eixos, para não distorcer distâncias). */
function projetar(brutos: MapaProximidade["pontos"]) {
  const xs = brutos.map((p) => p.x);
  const ys = brutos.map((p) => p.y);
  const [minX, maxX, minY, maxY] = [Math.min(...xs), Math.max(...xs), Math.min(...ys), Math.max(...ys)];
  const escala = Math.min((L - 2 * MARGEM) / (maxX - minX || 1), (A - 2 * MARGEM) / (maxY - minY || 1));
  const dx = (L - (maxX - minX) * escala) / 2;
  const dy = (A - (maxY - minY) * escala) / 2;
  const pontos: Ponto[] = brutos.map((p) => ({ ...p, px: dx + (p.x - minX) * escala, py: A - (dy + (p.y - minY) * escala) }));

  const grupos = new Map<string, Ponto[]>();
  for (const p of pontos) {
    const sigla = p.deputado.partido ?? "Sem partido";
    grupos.set(sigla, [...(grupos.get(sigla) ?? []), p]);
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
  const partidos = [...grupos.keys()].sort((a, b) => a.localeCompare(b));
  return { pontos, rotulos, partidos };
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
    r.x = Math.min(L - MARGEM, Math.max(MARGEM, r.x));
    r.y = Math.min(A - MARGEM, Math.max(MARGEM, r.y));
  }
  return ajustados;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
