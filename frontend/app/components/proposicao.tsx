import type { Step } from "~/lib/etapas";
import { number } from "~/lib/formato";
import { IconOk } from "./icones";

/**
 * Stages of the legislative process, with the current one marked (and the time without activity). An ordered list:
 * on mobile the stages are stacked one below the other; from sm up, side by side with the line connecting them.
 */
export function Timeline({ steps: steps, stalledDays: stalledDays }: { steps: readonly Step[]; stalledDays: number | null }) {
  return (
    <ol className="flex flex-col gap-3 sm:flex-row sm:gap-0" aria-label="Etapas do processo legislativo">
      {steps.map((e, i) => (
        <li key={e.nome} className="flex min-w-0 flex-1 items-start gap-3 sm:flex-col">
          <div className="flex items-center sm:w-full" aria-hidden="true">
            <span
              className={`flex size-6 shrink-0 items-center justify-center rounded-full ${
                e.estado === "concluida"
                  ? "bg-serie-1 text-white dark:text-slate-950"
                  : e.estado === "atual"
                    ? "border-2 border-serie-1 bg-white dark:bg-slate-900"
                    : "border-2 border-slate-300 dark:border-slate-600"
              }`}
            >
              {e.estado === "concluida" && <IconOk className="size-3.5" />}
              {e.estado === "atual" && <span className="size-2 rounded-full bg-serie-1" />}
            </span>
            {i < steps.length - 1 && (
              <span className={`mx-2 hidden h-0.5 flex-1 sm:block ${e.estado === "concluida" ? "bg-serie-1" : "bg-slate-200 dark:bg-slate-700"}`} />
            )}
          </div>
          <div className="flex min-w-0 flex-col sm:pr-3">
            <span className={`text-sm font-medium ${e.estado === "futura" ? "suave" : ""}`}>
              {e.nome}
              <span className="sr-only">: {e.estado === "concluida" ? "concluída" : e.estado === "atual" ? "etapa atual" : "ainda não"}</span>
            </span>
            {e.estado === "atual" && stalledDays != null && (
              <span className="suave text-xs tabular-nums">parada há {number(stalledDays)} dias</span>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
