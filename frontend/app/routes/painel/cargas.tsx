import { useEffect } from "react";
import { Form, useRevalidator } from "react-router";
import type { Route } from "./+types/cargas";
import { PageMeta } from "~/components/compartilhamento";
import { field, readForm } from "~/lib/conta.server";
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
} from "~/lib/painel.server";

export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

const KINDS: readonly LoadKind[] = ["cadastros", "ano", "proposicoes", "eventos", "votacoes", "despesas", "resumos"];

// Máximo de anos num intervalo, para evitar enfileirar centenas de tarefas por engano.
const MAX_INTERVAL = 40;

// Etapas esperadas por tipo de carga (nomes de recurso da Câmara, na ordem), para o checklist ao vivo.
const PROCEDURE_STEPS: Record<LoadKind, string[]> = {
  cadastros: ["legislaturas", "partidos", "deputados", "deputados_historico", "orgaos", "orgaos_deputados", "frentes", "frentes_deputados"],
  ano: [
    "proposicoes", "proposicoes_autores", "proposicoes_temas", "proposicoes_tramitacoes",
    "eventos", "eventos_orgaos", "eventos_presenca",
    "votacoes", "votacoes_votos", "votacoes_orientacoes", "votacoes_objetos", "votacoes_proposicoes",
    "despesas", "resumos",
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
    return { fila: await queueState(), anoAtual: currentYear, backendOk: true };
  } catch {
    return { fila: null as QueueState | null, anoAtual: currentYear, backendOk: false };
  }
}

type ActionResult = { ok?: string; erro?: string };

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
    if (!KINDS.includes(kind) || !positiveInteger(from) || !positiveInteger(until)) return { erro: "Parâmetros inválidos." };
    const start = Math.min(from, until);
    const end = Math.max(from, until);
    if (end - start + 1 > MAX_INTERVAL) return { erro: `Intervalo muito grande (máximo ${MAX_INTERVAL}).` };
    let queued = 0;
    for (let v = start; v <= end; v++) {
      const r = await enqueueLoad(kind, v, force);
      if (r.aceito) queued++;
    }
    if (queued === 0) return { erro: "O backend recusou os parâmetros." };
    return {
      ok:
        start === end
          ? `Enfileirado: ${kindLabel(kind)} ${start}.`
          : `Enfileirados: ${kindLabel(kind)} ${start}–${end} (${queued} tarefas).`,
    };
  } catch {
    return { erro: "Não foi possível falar com o backend. Ele está no ar?" };
  }
}

export default function LoadsPanel({ loaderData, actionData }: Route.ComponentProps) {
  const { fila: queue, anoAtual: currentYear, backendOk } = loaderData;
  const revalidator = useRevalidator();
  const active = !!queue && (!!queue.executando || queue.pendentes.length > 0);

  // Progresso ao vivo (melhoria com JS; sem JS, recarregue): enquanto houver tarefa rodando ou na fila, revalida.
  useEffect(() => {
    if (!active) return;
    const id = setInterval(() => {
      if (revalidator.state === "idle") revalidator.revalidate();
    }, 2000);
    return () => clearInterval(id);
  }, [active, revalidator]);

  return (
    <>
      <PageMeta titulo="Cargas de dados" indexar={false} />
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold">Cargas de dados</h1>
            <p className="mt-1 text-sm suave">
              Enfileire cargas da Câmara; elas rodam uma de cada vez, com o progresso de cada etapa ao vivo.
            </p>
          </div>
          {active && (
            <span className="chip">
              <Point tom="exec" pulsa /> {revalidator.state !== "idle" ? "atualizando…" : "ao vivo"}
            </span>
          )}
        </div>

        {!backendOk && <Notice tom="erro">Não foi possível falar com o backend. Confira se a API está no ar.</Notice>}
        {actionData?.erro && <Notice tom="erro">{actionData.erro}</Notice>}
        {actionData?.ok && <Notice tom="ok">{actionData.ok}</Notice>}

        <Enqueue anoAtual={currentYear} />

        {queue?.executando ? (
          <Execution tarefa={queue.executando} />
        ) : (
          <section className="cartao p-5 text-sm suave">Nenhuma carga em execução.</section>
        )}

        {queue && queue.pendentes.length > 0 && <Pending tarefas={queue.pendentes} />}

        {queue && <History tarefas={queue.concluidas} />}
      </div>
    </>
  );
}

// ---- Enfileirar ----

function Enqueue({ anoAtual: currentYear }: { anoAtual: number }) {
  return (
    <section className="cartao p-5">
      <h2 className="rotulo">Enfileirar carga</h2>
      <Form method="post" className="mt-3 flex flex-wrap items-end gap-3">
        <input type="hidden" name="intent" value="enfileirar" />
        <label className="flex min-w-44 flex-col gap-1.5">
          <span className="text-sm font-medium">Tipo de dado</span>
          <select name="tipo" defaultValue="ano" className="campo">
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
          <input type="number" name="de" defaultValue={currentYear} required className="campo" />
        </label>
        <label className="flex w-24 flex-col gap-1.5">
          <span className="text-sm font-medium">
            Até <span className="font-normal suave">(opc.)</span>
          </span>
          <input type="number" name="ate" placeholder="—" className="campo" />
        </label>
        <label className="flex items-center gap-2 py-2 text-sm">
          <input type="checkbox" name="forcar" className="chave" />
          Forçar
        </label>
        <button type="submit" className="botao-primario">
          Adicionar à fila
        </button>
      </Form>
      <p className="mt-2 text-xs suave">
        O número é o <strong>ano</strong> (ou a <strong>legislatura</strong>, para cadastros). Preencha <strong>Até</strong>
        para um intervalo (ex.: de 2019 a {currentYear}) — uma tarefa por ano. Para um banco vazio: carregue os{" "}
        <strong>cadastros</strong> (legislatura 57) e depois os <strong>anos</strong>. “Forçar” recarrega mesmo sem
        mudança no arquivo.
      </p>
    </section>
  );
}

// ---- Execução (com etapas ao vivo) ----

function Execution({ tarefa: task }: { tarefa: Task }) {
  const steps = levelSteps(task);
  const finished = steps.filter((e) => e.estado === "feito").length;
  const total = steps.length;
  const pct = total ? Math.round((finished / total) * 100) : 0;
  return (
    <section className="cartao overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 p-5 dark:border-slate-800">
        <div className="flex items-center gap-2.5">
          <Point tom="exec" pulsa />
          <span className="font-semibold">{task.descricao}</span>
          <StatusChip situacao={task.situacao} />
        </div>
        <span className="text-sm suave tabular-nums">
          {finished} de {total} etapas · {pct}%
        </span>
      </div>
      <div className="h-1.5 w-full bg-slate-100 dark:bg-slate-800">
        <div className="h-full bg-marca-600 transition-all dark:bg-marca-400" style={{ width: `${pct}%` }} />
      </div>
      <ol className="divide-y divide-slate-100 dark:divide-slate-800">
        {steps.map((e) => (
          <li key={e.recurso} className="flex items-center gap-3 px-5 py-2.5">
            <StepIcon estado={e.estado} situacao={e.etapa?.situacao} />
            <span className="flex-1 text-sm">{resourceLabel(e.recurso)}</span>
            {e.etapa ? (
              <>
                <span className="text-xs suave tabular-nums">{number(e.etapa.linhasGravadas)} gravadas</span>
                <StepStatusTag situacao={e.etapa.situacao} />
              </>
            ) : (
              <span className="text-xs suave">{e.estado === "executando" ? "em andamento…" : "na fila"}</span>
            )}
          </li>
        ))}
      </ol>
    </section>
  );
}

// ---- Pendentes ----

function Pending({ tarefas: tasks }: { tarefas: Task[] }) {
  return (
    <section>
      <h2 className="rotulo mb-2">Na fila ({tasks.length})</h2>
      <ul className="flex flex-col gap-2">
        {tasks.map((t, i) => (
          <li key={t.id} className="flex items-center gap-3 cartao px-4 py-2.5">
            <span className="grid size-6 shrink-0 place-items-center rounded-full bg-slate-100 text-xs font-semibold suave dark:bg-slate-800">
              {i + 1}
            </span>
            <span className="flex-1 text-sm">{t.descricao}</span>
            <Form method="post">
              <input type="hidden" name="intent" value="cancelar" />
              <input type="hidden" name="id" value={t.id} />
              <button type="submit" className="botao text-xs">
                Cancelar
              </button>
            </Form>
          </li>
        ))}
      </ul>
    </section>
  );
}

// ---- Histórico ----

function History({ tarefas: tasks }: { tarefas: Task[] }) {
  return (
    <section>
      <div className="mb-2 flex items-center justify-between">
        <h2 className="rotulo">Histórico</h2>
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
        <p className="text-sm suave">Nenhuma tarefa terminada nesta sessão.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {tasks.map((t) => (
            <li key={t.id} className="cartao">
              <details>
                <summary className="flex cursor-pointer list-none items-center gap-3 px-4 py-3">
                  <Point tom={taskTone(t.situacao)} />
                  <span className="flex-1 text-sm font-medium">{t.descricao}</span>
                  <StatusChip situacao={t.situacao} />
                  <span className="text-xs suave">{t.etapas.length} etapas</span>
                </summary>
                <div className="border-t border-slate-100 px-4 py-2 dark:border-slate-800">
                  {t.erro && <p className="py-1 text-sm text-red-700 dark:text-red-300">Erro: {t.erro}</p>}
                  <ul className="flex flex-col">
                    {t.etapas.map((e) => (
                      <li key={e.recurso} className="flex items-center gap-3 py-1.5 text-sm">
                        <StepStatusTag situacao={e.situacao} />
                        <span className="flex-1">{resourceLabel(e.recurso)}</span>
                        <span className="text-xs suave tabular-nums">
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

// ---- Peças visuais ----

type StepState = { recurso: string; etapa: Step | null; estado: "feito" | "executando" | "pendente" };

/** Casa as etapas esperadas do tipo com as já concluídas, para um checklist ao vivo. */
function levelSteps(t: Task): StepState[] {
  const expectedValues = PROCEDURE_STEPS[t.tipo] ?? [];
  const finishedItems = new Map(t.etapas.map((e) => [e.recurso, e] as const));
  const extras = t.etapas.map((e) => e.recurso).filter((r) => !expectedValues.includes(r));
  const order = [...expectedValues, ...extras];
  let markedRunning = false;
  return order.map((resource): StepState => {
    const step = finishedItems.get(resource) ?? null;
    if (step) return { recurso: resource, etapa: step, estado: "feito" };
    if (t.situacao === "EXECUTANDO" && !markedRunning) {
      markedRunning = true;
      return { recurso: resource, etapa: null, estado: "executando" };
    }
    return { recurso: resource, etapa: null, estado: "pendente" };
  });
}

function StepIcon({ estado: state, situacao: situation }: { estado: "feito" | "executando" | "pendente"; situacao?: StepStatus }) {
  if (state === "executando") return <Point tom="exec" pulsa />;
  if (state === "pendente") return <Point tom="pendente" />;
  return <Point tom={stepTone(situation)} />;
}

function Point({ tom: tone, pulsa: pulse }: { tom: Tone; pulsa?: boolean }) {
  return <span className={`inline-block size-2.5 shrink-0 rounded-full ${DOT_COLOR[tone]} ${pulse ? "animate-pulse" : ""}`} aria-hidden />;
}

function StepStatusTag({ situacao: situation }: { situacao: StepStatus }) {
  return <span className={`text-xs font-medium ${TEXT_COLOR[stepTone(situation)]}`}>{STEP_LABEL[situation]}</span>;
}

function StatusChip({ situacao: situation }: { situacao: Task["situacao"] }) {
  const tone = taskTone(situation);
  return <span className={`chip ${TEXT_COLOR[tone]}`}>{TASK_LABEL[situation]}</span>;
}

function Notice({ tom: tone, children }: { tom: "ok" | "erro"; children: React.ReactNode }) {
  const color =
    tone === "ok"
      ? "bg-marca-50 text-marca-800 dark:bg-marca-950/60 dark:text-marca-200"
      : "bg-red-50 text-red-800 dark:bg-red-950/60 dark:text-red-200";
  return <p className={`rounded-lg px-3 py-2 text-sm ${color}`}>{children}</p>;
}

// ---- Tons, rótulos, formatação ----

type Tone = "ok" | "neutro" | "aviso" | "erro" | "exec" | "pendente";

const DOT_COLOR: Record<Tone, string> = {
  ok: "bg-marca-600 dark:bg-marca-400",
  neutro: "bg-slate-400",
  aviso: "bg-ouro-500",
  erro: "bg-red-500",
  exec: "bg-destaque-500",
  pendente: "bg-slate-300 dark:bg-slate-600",
};

const TEXT_COLOR: Record<Tone, string> = {
  ok: "text-marca-700 dark:text-marca-300",
  neutro: "suave",
  aviso: "text-ouro-700 dark:text-ouro-300",
  erro: "text-red-700 dark:text-red-300",
  exec: "text-destaque-700 dark:text-destaque-300",
  pendente: "suave",
};

function stepTone(s?: StepStatus): Tone {
  switch (s) {
    case "CONCLUIDA": return "ok";
    case "SEM_MUDANCAS": return "neutro";
    case "INDISPONIVEL": return "aviso";
    case "FALHOU":
    case "RECUSADA": return "erro";
    default: return "pendente";
  }
}

function taskTone(s: Task["situacao"]): Tone {
  switch (s) {
    case "CONCLUIDA": return "ok";
    case "EXECUTANDO": return "exec";
    case "FALHOU": return "erro";
    case "CANCELADA": return "neutro";
    default: return "pendente";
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

export { ErrorBoundary } from "~/lib/rota";
