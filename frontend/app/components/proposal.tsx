/**
 * Legislative proposal components: the timeline of the stages of the legislative process.
 *
 * @module ~/components/proposal
 * @layer presentation
 */
import type { Step } from "~/lib/steps";
import { number } from "~/lib/format";
import { IconOk } from "./icons";

/**
 * Stages of the legislative process, with the current one marked (and the time without activity). An ordered list:
 * on mobile the stages are stacked one below the other; from sm up, side by side with the line connecting them.
 */
export function Timeline({ steps: steps, stalledDays: stalledDays }: { steps: readonly Step[]; stalledDays: number | null }) {
  return (
    <ol className="flex flex-col gap-3 sm:flex-row sm:gap-0" aria-label="Etapas do processo legislativo">
      {steps.map((e, i) => (
        <li key={e.name} className="flex min-w-0 flex-1 items-start gap-3 sm:flex-col">
          <div className="flex items-center sm:w-full" aria-hidden="true">
            <span
              className={`flex size-6 shrink-0 items-center justify-center rounded-full ${
                e.state === "done"
                  ? "bg-series-1 text-white dark:text-slate-950"
                  : e.state === "current"
                    ? "border-2 border-series-1 bg-white dark:bg-slate-900"
                    : "border-2 border-slate-300 dark:border-slate-600"
              }`}
            >
              {e.state === "done" && <IconOk className="size-3.5" />}
              {e.state === "current" && <span className="size-2 rounded-full bg-series-1" />}
            </span>
            {i < steps.length - 1 && (
              <span className={`mx-2 hidden h-0.5 flex-1 sm:block ${e.state === "done" ? "bg-series-1" : "bg-slate-200 dark:bg-slate-700"}`} />
            )}
          </div>
          <div className="flex min-w-0 flex-col sm:pr-3">
            <span className={`text-sm font-medium ${e.state === "upcoming" ? "muted" : ""}`}>
              {e.name}
              <span className="sr-only">: {e.state === "done" ? "concluída" : e.state === "current" ? "etapa atual" : "ainda não"}</span>
            </span>
            {e.state === "current" && stalledDays != null && (
              <span className="muted text-xs tabular-nums">parada há {number(stalledDays)} dias</span>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
