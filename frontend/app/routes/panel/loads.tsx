/**
 * Data loads panel: enqueue loads of the Chamber's data, follow each step live, cancel and see the history.
 *
 * @module ~/routes/panel/loads
 * @layer presentation
 * @route /painel
 */
import { useEffect } from "react";
import { Form, useRevalidator } from "react-router";
import type { Route } from "./+types/loads";
import { PageMeta } from "~/components/sharing";
import { field, readForm } from "~/lib/account.server";
import {
  cancelTask,
  enqueueLoad,
  requirePanelSameOrigin,
  requirePanel,
  queueState,
  clearHistory,
  type QueueState,
  type Step,
  type StepStatus,
  type Task,
  type LoadKind,
} from "~/lib/panel.server";

export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

const KINDS: readonly LoadKind[] = ["cadastros", "ano", "proposicoes", "eventos", "votacoes", "despesas", "resumos"];

// Maximum number of years in a range, to avoid queuing hundreds of tasks by mistake.
const MAX_INTERVAL = 40;

// Expected steps per data load type (Chamber resource names, in order), for the live checklist.
const PROCEDURE_STEPS: Record<LoadKind, string[]> = {
  cadastros: ["legislaturas", "partidos", "deputados", "deputados_historico", "orgaos", "orgaos_deputados", "frentes", "frentes_deputados"],
  ano: [
    "proposicoes",
    "proposicoes_autores",
    "proposicoes_temas",
    "proposicoes_tramitacoes",
    "eventos",
    "eventos_orgaos",
    "eventos_presenca",
    "votacoes",
    "votacoes_votos",
    "votacoes_orientacoes",
    "votacoes_objetos",
    "votacoes_proposicoes",
    "despesas",
    "resumos",
  ],
  proposicoes: ["proposicoes", "proposicoes_autores", "proposicoes_temas", "proposicoes_tramitacoes", "resumos"],
  eventos: ["eventos", "eventos_orgaos", "eventos_presenca", "resumos"],
  votacoes: ["votacoes", "votacoes_votos", "votacoes_orientacoes", "votacoes_objetos", "votacoes_proposicoes", "resumos"],
  despesas: ["despesas"],
  resumos: ["resumos"],
};

export async function loader({ request }: Route.LoaderArgs) {
  requirePanel(request);
  const currentYear = new Date().getFullYear();
  try {
    return { queue: await queueState(), currentYear, backendOk: true };
  } catch {
    return { queue: null as QueueState | null, currentYear, backendOk: false };
  }
}

type ActionResult = { ok?: string; error?: string };

export async function action({ request }: Route.ActionArgs): Promise<ActionResult> {
  requirePanel(request);
  requirePanelSameOrigin(request);
  const f = await readForm(request);
  const intent = field(f, "intent");
  try {
    if (intent === "cancelar") {
      await cancelTask(Number(field(f, "id")));
      return { ok: "Tarefa cancelada." };
    }
    if (intent === "limpar") {
      await clearHistory();
      return { ok: "Histórico limpo." };
    }
    const kind = field(f, "tipo") as LoadKind;
    const from = Number(field(f, "de"));
    const untilText = field(f, "ate").trim();
    const until = untilText ? Number(untilText) : from;
    const force = field(f, "forcar") === "on";
    if (!KINDS.includes(kind) || !positiveInteger(from) || !positiveInteger(until)) return { error: "Parâmetros inválidos." };
    const start = Math.min(from, until);
    const end = Math.max(from, until);
    if (end - start + 1 > MAX_INTERVAL) return { error: `Intervalo muito grande (máximo ${MAX_INTERVAL}).` };
    let queued = 0;
    for (let v = start; v <= end; v++) {
      const r = await enqueueLoad(kind, v, force);
      if (r.accepted) queued++;
    }
    if (queued === 0) return { error: "O backend recusou os parâmetros." };
    return {
      ok: start === end ? `Enfileirado: ${kindLabel(kind)} ${start}.` : `Enfileirados: ${kindLabel(kind)} ${start}–${end} (${queued} tarefas).`,
    };
  } catch {
    return { error: "Não foi possível falar com o backend. Ele está no ar?" };
  }
}

export default function LoadsPanel({ loaderData, actionData }: Route.ComponentProps) {
  const { queue, currentYear, backendOk } = loaderData;
  const revalidator = useRevalidator();
  const active = !!queue && (!!queue.executando || queue.pendentes.length > 0);

  // Live progress (a JS enhancement; without JS, reload): revalidates while a task is running or queued.
  useEffect(() => {
    if (!active) return;
    const id = setInterval(() => {
      if (revalidator.state === "idle") revalidator.revalidate();
    }, 2000);
    return () => clearInterval(id);
  }, [active, revalidator]);

  return (
    <>
      <PageMeta title="Cargas de dados" index={false} />
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold">Cargas de dados</h1>
            <p className="mt-1 text-sm muted">Enfileire cargas da Câmara; elas rodam uma de cada vez, com o progresso de cada etapa ao vivo.</p>
          </div>
          {active && (
            <span className="chip">
              <Point tone="running" pulse /> {revalidator.state !== "idle" ? "atualizando…" : "ao vivo"}
            </span>
          )}
        </div>

        {!backendOk && <Notice tone="error">Não foi possível falar com o backend. Confira se a API está no ar.</Notice>}
        {actionData?.error && <Notice tone="error">{actionData.error}</Notice>}
        {actionData?.ok && <Notice tone="ok">{actionData.ok}</Notice>}

        <Enqueue currentYear={currentYear} />

        {queue?.executando ? <Execution task={queue.executando} /> : <section className="card p-5 text-sm muted">Nenhuma carga em execução.</section>}

        {queue && queue.pendentes.length > 0 && <Pending tasks={queue.pendentes} />}

        {queue && <History tasks={queue.concluidas} />}
      </div>
    </>
  );
}

// ---- Enqueue ----

interface EnqueueProps {
  currentYear: number;
}

function Enqueue({ currentYear }: EnqueueProps) {
  return (
    <section className="card p-5">
      <h2 className="label">Enfileirar carga</h2>
      <Form method="post" className="mt-3 flex flex-wrap items-end gap-3">
        <input type="hidden" name="intent" value="enfileirar" />
        <label className="flex min-w-44 flex-col gap-1.5">
          <span className="text-sm font-medium">Tipo de dado</span>
          <select name="tipo" defaultValue="ano" className="field">
            <option value="cadastros">Cadastros (deputados, partidos, órgãos, frentes)</option>
            <option value="ano">Ano completo (tudo do ano)</option>
            <option value="proposicoes">Proposições (ano)</option>
            <option value="eventos">Eventos (ano)</option>
            <option value="votacoes">Votações (ano)</option>
            <option value="despesas">Despesas da cota (ano)</option>
            <option value="resumos">Resumos / métricas (ano)</option>
          </select>
        </label>
        <label className="flex w-24 flex-col gap-1.5">
          <span className="text-sm font-medium">De</span>
          <input type="number" name="de" defaultValue={currentYear} required className="field" />
        </label>
        <label className="flex w-24 flex-col gap-1.5">
          <span className="text-sm font-medium">
            Até <span className="font-normal muted">(opc.)</span>
          </span>
          <input type="number" name="ate" placeholder="—" className="field" />
        </label>
        <label className="flex items-center gap-2 py-2 text-sm">
          <input type="checkbox" name="forcar" className="switch" />
          Forçar
        </label>
        <button type="submit" className="btn-primary">
          Adicionar à fila
        </button>
      </Form>
      <p className="mt-2 text-xs muted">
        O número é o <strong>ano</strong> (ou a <strong>legislatura</strong>, para cadastros). Preencha <strong>Até</strong>
        para um intervalo (ex.: de 2019 a {currentYear}) — uma tarefa por ano. Para um banco vazio: carregue os <strong>cadastros</strong>{" "}
        (legislatura 57) e depois os <strong>anos</strong>. “Forçar” recarrega mesmo sem mudança no arquivo.
      </p>
    </section>
  );
}

// ---- Execution (with live steps) ----

interface ExecutionProps {
  task: Task;
}

function Execution({ task }: ExecutionProps) {
  const steps = levelSteps(task);
  const finished = steps.filter((e) => e.state === "done").length;
  const total = steps.length;
  const pct = total ? Math.round((finished / total) * 100) : 0;

  return (
    <section className="card overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 p-5 dark:border-slate-800">
        <div className="flex items-center gap-2.5">
          <Point tone="running" pulse />
          <span className="font-semibold">{task.descricao}</span>
          <StatusChip situation={task.situacao} />
        </div>
        <span className="text-sm muted tabular-nums">
          {finished} de {total} etapas · {pct}%
        </span>
      </div>
      <div
        className="h-1.5 w-full bg-slate-100 dark:bg-slate-800"
        role="progressbar"
        aria-label={`Progresso: ${task.descricao}`}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={pct}
        aria-valuetext={`${finished} de ${total} etapas`}
      >
        <div className="h-full bg-brand-600 transition-all dark:bg-brand-400" style={{ width: `${pct}%` }} />
      </div>
      <ol className="divide-y divide-slate-100 dark:divide-slate-800">
        {steps.map((e) => (
          <li key={e.resource} className="flex items-center gap-3 px-5 py-2.5">
            <StepIcon state={e.state} situation={e.step?.situacao} />
            <span className="flex-1 text-sm">{resourceLabel(e.resource)}</span>
            {e.step ? (
              <>
                <span className="text-xs muted tabular-nums">{number(e.step.linhasGravadas)} gravadas</span>
                <StepStatusTag situation={e.step.situacao} />
              </>
            ) : (
              <span className="text-xs muted">{e.state === "running" ? "em andamento…" : "na fila"}</span>
            )}
          </li>
        ))}
      </ol>
    </section>
  );
}

// ---- Pending ----

interface PendingProps {
  tasks: Task[];
}

function Pending({ tasks }: PendingProps) {
  return (
    <section>
      <h2 className="label mb-2">Na fila ({tasks.length})</h2>
      <ul className="flex flex-col gap-2">
        {tasks.map((t, i) => (
          <li key={t.id} className="flex items-center gap-3 card px-4 py-2.5">
            <span className="grid size-6 shrink-0 place-items-center rounded-full bg-slate-100 text-xs font-semibold muted dark:bg-slate-800">
              {i + 1}
            </span>
            <span className="flex-1 text-sm">{t.descricao}</span>
            <Form method="post">
              <input type="hidden" name="intent" value="cancelar" />
              <input type="hidden" name="id" value={t.id} />
              <button type="submit" className="btn text-xs" aria-label={`Cancelar ${t.descricao}`}>
                Cancelar
              </button>
            </Form>
          </li>
        ))}
      </ul>
    </section>
  );
}

// ---- History ----

interface HistoryProps {
  tasks: Task[];
}

function History({ tasks }: HistoryProps) {
  return (
    <section>
      <div className="mb-2 flex items-center justify-between">
        <h2 className="label">Histórico</h2>
        {tasks.length > 0 && (
          <Form method="post">
            <input type="hidden" name="intent" value="limpar" />
            <button type="submit" className="link text-xs">
              Limpar
            </button>
          </Form>
        )}
      </div>
      {tasks.length === 0 ? (
        <p className="text-sm muted">Nenhuma tarefa terminada nesta sessão.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {tasks.map((t) => (
            <li key={t.id} className="card">
              <details>
                <summary className="flex cursor-pointer list-none items-center gap-3 px-4 py-3">
                  <Point tone={taskTone(t.situacao)} />
                  <span className="flex-1 text-sm font-medium">{t.descricao}</span>
                  <StatusChip situation={t.situacao} />
                  <span className="text-xs muted">{t.etapas.length} etapas</span>
                </summary>
                <div className="border-t border-slate-100 px-4 py-2 dark:border-slate-800">
                  {t.erro && <p className="py-1 text-sm text-red-700 dark:text-red-300">Erro: {t.erro}</p>}
                  <ul className="flex flex-col">
                    {t.etapas.map((e) => (
                      <li key={e.recurso} className="flex items-center gap-3 py-1.5 text-sm">
                        <StepStatusTag situation={e.situacao} />
                        <span className="flex-1">{resourceLabel(e.recurso)}</span>
                        <span className="text-xs muted tabular-nums">
                          {number(e.linhasGravadas)} / {number(e.linhasLidas)}
                        </span>
                      </li>
                    ))}
                  </ul>
                </div>
              </details>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

// ---- Visual pieces ----

type StepState = { resource: string; step: Step | null; state: "done" | "running" | "pending" };

/** Matches the type's expected steps with the ones already completed, for a live checklist. */
function levelSteps(t: Task): StepState[] {
  const expectedValues = PROCEDURE_STEPS[t.tipo] ?? [];
  const finishedItems = new Map(t.etapas.map((e) => [e.recurso, e] as const));
  const extras = t.etapas.map((e) => e.recurso).filter((r) => !expectedValues.includes(r));
  const order = [...expectedValues, ...extras];
  let markedRunning = false;
  return order.map((resource): StepState => {
    const step = finishedItems.get(resource) ?? null;
    if (step) return { resource, step, state: "done" };
    if (t.situacao === "EXECUTANDO" && !markedRunning) {
      markedRunning = true;
      return { resource, step: null, state: "running" };
    }
    return { resource, step: null, state: "pending" };
  });
}

interface StepIconProps {
  state: "done" | "running" | "pending";
  situation?: StepStatus;
}

function StepIcon({ state, situation }: StepIconProps) {
  if (state === "running") return <Point tone="running" pulse />;
  if (state === "pending") return <Point tone="pending" />;

  return <Point tone={stepTone(situation)} />;
}

interface PointProps {
  tone: Tone;
  pulse?: boolean;
}

function Point({ tone, pulse }: PointProps) {
  return <span className={`inline-block size-2.5 shrink-0 rounded-full ${DOT_COLOR[tone]} ${pulse ? "animate-pulse" : ""}`} aria-hidden />;
}

interface StepStatusTagProps {
  situation: StepStatus;
}

function StepStatusTag({ situation }: StepStatusTagProps) {
  return <span className={`text-xs font-medium ${TEXT_COLOR[stepTone(situation)]}`}>{STEP_LABEL[situation]}</span>;
}

interface StatusChipProps {
  situation: Task["situacao"];
}

function StatusChip({ situation }: StatusChipProps) {
  const tone = taskTone(situation);

  return <span className={`chip ${TEXT_COLOR[tone]}`}>{TASK_LABEL[situation]}</span>;
}

interface NoticeProps {
  tone: "ok" | "error";
  children: React.ReactNode;
}

function Notice({ tone, children }: NoticeProps) {
  const color =
    tone === "ok"
      ? "bg-brand-50 text-brand-800 dark:bg-brand-950/60 dark:text-brand-200"
      : "bg-red-50 text-red-800 dark:bg-red-950/60 dark:text-red-200";

  return (
    <p role={tone === "error" ? "alert" : "status"} className={`rounded-lg px-3 py-2 text-sm ${color}`}>
      {children}
    </p>
  );
}

// ---- Tones, labels, formatting ----

type Tone = "ok" | "neutral" | "warning" | "error" | "running" | "pending";

const DOT_COLOR: Record<Tone, string> = {
  ok: "bg-brand-600 dark:bg-brand-400",
  neutral: "bg-slate-400",
  warning: "bg-gold-500",
  error: "bg-red-500",
  running: "bg-accent-500",
  pending: "bg-slate-300 dark:bg-slate-600",
};

const TEXT_COLOR: Record<Tone, string> = {
  ok: "text-brand-700 dark:text-brand-300",
  neutral: "muted",
  warning: "text-gold-700 dark:text-gold-300",
  error: "text-red-700 dark:text-red-300",
  running: "text-accent-700 dark:text-accent-300",
  pending: "muted",
};

function stepTone(s?: StepStatus): Tone {
  switch (s) {
    case "CONCLUIDA":
      return "ok";
    case "SEM_MUDANCAS":
      return "neutral";
    case "INDISPONIVEL":
      return "warning";
    case "FALHOU":
    case "RECUSADA":
      return "error";
    default:
      return "pending";
  }
}

function taskTone(s: Task["situacao"]): Tone {
  switch (s) {
    case "CONCLUIDA":
      return "ok";
    case "EXECUTANDO":
      return "running";
    case "FALHOU":
      return "error";
    case "CANCELADA":
      return "neutral";
    default:
      return "pending";
  }
}

const STEP_LABEL: Record<StepStatus, string> = {
  CONCLUIDA: "concluída",
  SEM_MUDANCAS: "sem mudança",
  INDISPONIVEL: "indisponível",
  FALHOU: "falhou",
  RECUSADA: "recusada",
};

const TASK_LABEL: Record<Task["situacao"], string> = {
  PENDENTE: "pendente",
  EXECUTANDO: "em execução",
  CONCLUIDA: "concluída",
  FALHOU: "falhou",
  CANCELADA: "cancelada",
};

function kindLabel(t: LoadKind): string {
  return {
    cadastros: "Cadastros",
    ano: "Ano",
    proposicoes: "Proposições",
    eventos: "Eventos",
    votacoes: "Votações",
    despesas: "Despesas",
    resumos: "Resumos",
  }[t];
}

function resourceLabel(resource: string): string {
  const text = resource.replace(/_/g, " · ").replace(/\b\w/, (c) => c.toUpperCase());
  return text;
}

function number(n: number): string {
  return n.toLocaleString("pt-BR");
}

function positiveInteger(n: number): boolean {
  return Number.isInteger(n) && n > 0;
}

export { ErrorBoundary } from "~/lib/route";
