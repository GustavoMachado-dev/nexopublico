import type { Etapa } from "~/lib/etapas";
import { numero } from "~/lib/formato";
import { IconeOk } from "./icones";

/**
 * Etapas do processo legislativo, com a atual marcada (e o tempo sem movimentação). Uma lista ordenada: no
 * celular as etapas ficam uma abaixo da outra; a partir de sm, lado a lado com a linha que as liga.
 */
export function LinhaDoTempo({ etapas, diasParada }: { etapas: readonly Etapa[]; diasParada: number | null }) {
  return (
    <ol className="flex flex-col gap-3 sm:flex-row sm:gap-0" aria-label="Etapas do processo legislativo">
      {etapas.map((e, i) => (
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
              {e.estado === "concluida" && <IconeOk className="size-3.5" />}
              {e.estado === "atual" && <span className="size-2 rounded-full bg-serie-1" />}
            </span>
            {i < etapas.length - 1 && (
              <span className={`mx-2 hidden h-0.5 flex-1 sm:block ${e.estado === "concluida" ? "bg-serie-1" : "bg-slate-200 dark:bg-slate-700"}`} />
            )}
          </div>
          <div className="flex min-w-0 flex-col sm:pr-3">
            <span className={`text-sm font-medium ${e.estado === "futura" ? "suave" : ""}`}>
              {e.nome}
              <span className="sr-only">: {e.estado === "concluida" ? "concluída" : e.estado === "atual" ? "etapa atual" : "ainda não"}</span>
            </span>
            {e.estado === "atual" && diasParada != null && (
              <span className="suave text-xs tabular-nums">parada há {numero(diasParada)} dias</span>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
