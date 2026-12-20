/**
 * Vote tallies of a roll-call voting event: the full scoreboard and the thin bar used in lists.
 *
 * @module ~/components/voting
 * @layer presentation
 */
import { number } from "~/lib/format";
import { SHARED_CAVEATS } from "~/lib/metrics";
import type { VotingEventDetail } from "~/types/voting";
import { VOTE_COLOR } from "./charts";

/** Vote tally of a roll-call voting event: Sim, Não, abstentions and obstructions. */
export type VoteTally = { sim: number; nao: number; abstencao: number; obstrucao: number };

/**
 * Vote tally of a roll-call voting event: the Chamber's for Sim and Não and, for abstention and obstruction, the
 * sum over parties. A symbolic (non-roll-call) vote has no tally (null).
 */
export function votingScore(v: VotingEventDetail): VoteTally | null {
  if (!v.nominal) return null;
  const totals = v.partidos.reduce(
    (t, p) => ({ sim: t.sim + p.sim, nao: t.nao + p.nao, abstencao: t.abstencao + p.abstencao, obstrucao: t.obstrucao + p.obstrucao }),
    { sim: 0, nao: 0, abstencao: 0, obstrucao: 0 },
  );
  return { sim: v.placar?.sim ?? totals.sim, nao: v.placar?.nao ?? totals.nao, abstencao: totals.abstencao, obstrucao: totals.obstrucao };
}

interface VotingScoreboardProps {
  score: VoteTally;
}

/**
 * Vote tally in a wide bar, with Sim and Não written inside (when the segment fits the text); abstention and
 * obstruction on a line below. Used on the voting event page and in the embedded chart.
 */
export function VotingScoreboard({ score }: VotingScoreboardProps) {
  const slices = [
    { label: "Sim", value: score.sim, text: "text-white dark:text-slate-950" },
    { label: "Não", value: score.nao, text: "text-slate-950" },
    { label: "Abstenção", value: score.abstencao, text: "text-white dark:text-slate-950" },
    { label: "Obstrução", value: score.obstrucao, text: "text-slate-950" },
  ] as const;
  const total = slices.reduce((s, f) => s + f.value, 0);

  return (
    <div className="flex flex-col gap-3">
      <p className="sr-only">Placar: {slices.map((f) => `${f.label} ${number(f.value)}`).join(", ")}.</p>
      {/* Segments with a 2 px gap; text only appears where the segment takes at least 12% of the bar. */}
      <div className="flex h-9 w-full gap-0.5 overflow-hidden rounded-lg" aria-hidden="true">
        {total === 0 ? (
          <div className="flex-1 bg-slate-100 dark:bg-slate-800" />
        ) : (
          slices.map((f) =>
            f.value > 0 ? (
              <div
                key={f.label}
                className={`flex basis-0 items-center overflow-hidden px-3 text-sm font-semibold whitespace-nowrap ${VOTE_COLOR[f.label]} ${f.text}`}
                style={{ flexGrow: f.value, minWidth: 4 }}
                title={`${f.label}: ${number(f.value)}`}
              >
                {f.value / total >= 0.12 && `${f.label} ${number(f.value)}`}
              </div>
            ) : null,
          )
        )}
      </div>
      <div className="flex flex-wrap items-center gap-x-6 gap-y-1 text-sm" aria-hidden="true">
        {slices.map((f) => (
          <span key={f.label} className="inline-flex items-center gap-1.5">
            <span className={`inline-block size-2.5 rounded-sm ${VOTE_COLOR[f.label]}`} />
            <span className="muted">{f.label}</span>
            <span className="font-semibold tabular-nums">{number(f.value)}</span>
          </span>
        ))}
      </div>
      <p className="muted text-xs">Ausentes não aparecem no placar. {SHARED_CAVEATS.speaker}</p>
    </div>
  );
}

interface MiniScoreboardProps {
  yes: number;
  no: number;
  others: number;
}

/** Thin tally bar for lists: Sim, Não and the rest, with the numbers beside it. */
export function MiniScoreboard({ yes, no, others }: MiniScoreboardProps) {
  const total = yes + no + others;
  if (total === 0) return null;

  return (
    <div className="flex items-center gap-3">
      <div className="flex h-1.5 flex-1 gap-0.5 overflow-hidden rounded-full" aria-hidden="true">
        <span className="basis-0 bg-vote-yes" style={{ flexGrow: yes }} />
        <span className="basis-0 bg-vote-no" style={{ flexGrow: no }} />
        {others > 0 && <span className="basis-0 bg-vote-other" style={{ flexGrow: others }} />}
      </div>
      <span className="muted text-xs whitespace-nowrap tabular-nums">
        {number(yes)} sim · {number(no)} não
      </span>
    </div>
  );
}
