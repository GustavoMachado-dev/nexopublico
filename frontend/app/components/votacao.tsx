import { numero } from "~/lib/formato";
import type { VotacaoDetalhe } from "~/types/votacoes";
import { COR_VOTO } from "./graficos";

export type Placar = { sim: number; nao: number; abstencao: number; obstrucao: number };

/**
 * Placar de uma votação nominal: o da Câmara para Sim e Não e, para abstenção e obstrução, a soma dos partidos.
 * Votação simbólica não tem placar (null).
 */
export function placarDaVotacao(v: VotacaoDetalhe): Placar | null {
  if (!v.nominal) return null;
  const totais = v.partidos.reduce(
    (t, p) => ({ sim: t.sim + p.sim, nao: t.nao + p.nao, abstencao: t.abstencao + p.abstencao, obstrucao: t.obstrucao + p.obstrucao }),
    { sim: 0, nao: 0, abstencao: 0, obstrucao: 0 },
  );
  return { sim: v.placar?.sim ?? totais.sim, nao: v.placar?.nao ?? totais.nao, abstencao: totais.abstencao, obstrucao: totais.obstrucao };
}

/**
 * Placar numa barra larga, com Sim e Não escritos dentro (quando o trecho comporta o texto); abstenção e
 * obstrução numa linha abaixo. Página da votação e gráfico incorporado.
 */
export function PlacarVotacao({ placar }: { placar: Placar }) {
  const fatias = [
    { rotulo: "Sim", valor: placar.sim, texto: "text-white" },
    { rotulo: "Não", valor: placar.nao, texto: "text-slate-950" },
    { rotulo: "Abstenção", valor: placar.abstencao, texto: "text-white" },
    { rotulo: "Obstrução", valor: placar.obstrucao, texto: "text-slate-950" },
  ] as const;
  const total = fatias.reduce((s, f) => s + f.valor, 0);
  return (
    <div className="flex flex-col gap-3">
      <p className="sr-only">
        Placar: {fatias.map((f) => `${f.rotulo} ${numero(f.valor)}`).join(", ")}.
      </p>
      {/* Segmentos com vão de 2 px; o texto só aparece onde o trecho tem pelo menos 12% da barra. */}
      <div className="flex h-9 w-full gap-0.5 overflow-hidden rounded-lg" aria-hidden="true">
        {total === 0 ? (
          <div className="flex-1 bg-slate-100 dark:bg-slate-800" />
        ) : (
          fatias.map((f) =>
            f.valor > 0 ? (
              <div
                key={f.rotulo}
                className={`flex basis-0 items-center overflow-hidden px-3 text-sm font-semibold whitespace-nowrap ${COR_VOTO[f.rotulo]} ${f.texto}`}
                style={{ flexGrow: f.valor, minWidth: 4 }}
                title={`${f.rotulo}: ${numero(f.valor)}`}
              >
                {f.valor / total >= 0.12 && `${f.rotulo} ${numero(f.valor)}`}
              </div>
            ) : null,
          )
        )}
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-1 text-sm" aria-hidden="true">
        {fatias.map((f) => (
          <span key={f.rotulo} className="inline-flex items-center gap-1.5">
            <span className={`inline-block size-2.5 rounded-sm ${COR_VOTO[f.rotulo]}`} />
            <span className="suave">{f.rotulo}</span>
            <span className="font-semibold tabular-nums">{numero(f.valor)}</span>
          </span>
        ))}
      </div>
      <p className="suave text-xs">Ausentes não aparecem no placar. O Presidente da Câmara normalmente não vota.</p>
    </div>
  );
}

/** Barra de placar fina para listas: Sim, Não e o restante, com os números ao lado. */
export function MiniPlacar({ sim, nao, outros }: { sim: number; nao: number; outros: number }) {
  const total = sim + nao + outros;
  if (total === 0) return null;
  return (
    <div className="flex items-center gap-3">
      <div className="flex h-1.5 flex-1 gap-0.5 overflow-hidden rounded-full" aria-hidden="true">
        <span className="basis-0 bg-voto-sim" style={{ flexGrow: sim }} />
        <span className="basis-0 bg-voto-nao" style={{ flexGrow: nao }} />
        {outros > 0 && <span className="basis-0 bg-voto-outro" style={{ flexGrow: outros }} />}
      </div>
      <span className="suave text-xs whitespace-nowrap tabular-nums">
        {numero(sim)} sim · {numero(nao)} não
      </span>
    </div>
  );
}
