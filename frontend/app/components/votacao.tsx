import { numero } from "~/lib/formato";
import type { VotacaoDetalhe } from "~/types/votacoes";
import { BarraEmpilhada, COR_VOTO } from "./graficos";
import { Ressalva } from "./ui";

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

/** Números do placar, a barra empilhada e a ressalva sobre ausentes (página da votação e gráfico incorporado). */
export function PlacarVotacao({ placar }: { placar: Placar }) {
  return (
    <>
      <div className="mb-4 grid grid-cols-2 gap-3 sm:grid-cols-4">
        {(
          [
            ["Sim", placar.sim],
            ["Não", placar.nao],
            ["Abstenção", placar.abstencao],
            ["Obstrução", placar.obstrucao],
          ] as const
        ).map(([rotulo, valor]) => (
          <div key={rotulo} className="rounded-lg border border-slate-100 p-3 dark:border-slate-800">
            <div className="flex items-center gap-1.5 text-sm">
              <span className={`inline-block size-2.5 rounded-full ${COR_VOTO[rotulo]}`} aria-hidden="true" />
              {rotulo}
            </div>
            <div className="text-3xl font-semibold tabular-nums">{numero(valor)}</div>
          </div>
        ))}
      </div>
      <BarraEmpilhada
        altura="h-4"
        fatias={[
          { chave: "sim", rotulo: "Sim", valor: placar.sim, cor: COR_VOTO["Sim"] },
          { chave: "nao", rotulo: "Não", valor: placar.nao, cor: COR_VOTO["Não"] },
          { chave: "abst", rotulo: "Abstenção", valor: placar.abstencao, cor: COR_VOTO["Abstenção"] },
          { chave: "obst", rotulo: "Obstrução", valor: placar.obstrucao, cor: COR_VOTO["Obstrução"] },
        ]}
        formatar={numero}
      />
      <Ressalva className="mt-3">Ausentes não aparecem no placar. O Presidente da Câmara normalmente não vota.</Ressalva>
    </>
  );
}
