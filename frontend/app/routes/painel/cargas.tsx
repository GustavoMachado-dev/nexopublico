import { useEffect } from "react";
import { Form, useRevalidator } from "react-router";
import type { Route } from "./+types/cargas";
import { MetaPagina } from "~/components/compartilhamento";
import { campo, lerFormulario } from "~/lib/conta.server";
import {
  cancelarTarefa,
  enfileirarCarga,
  exigirMesmaOrigemPainel,
  exigirPainel,
  filaEstado,
  limparHistorico,
  type EstadoFila,
  type Etapa,
  type SituacaoEtapa,
  type Tarefa,
  type TipoCarga,
} from "~/lib/painel.server";

export function headers() {
  return { "Cache-Control": "private, no-store", "X-Robots-Tag": "noindex, nofollow" };
}

const TIPOS: readonly TipoCarga[] = ["cadastros", "ano", "proposicoes", "eventos", "votacoes", "despesas", "resumos"];

// Máximo de anos num intervalo, para evitar enfileirar centenas de tarefas por engano.
const MAX_INTERVALO = 40;

// Etapas esperadas por tipo de carga (nomes de recurso da Câmara, na ordem), para o checklist ao vivo.
const PASSOS: Record<TipoCarga, string[]> = {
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
  exigirPainel(request);
  const anoAtual = new Date().getFullYear();
  try {
    return { fila: await filaEstado(), anoAtual, backendOk: true };
  } catch {
    return { fila: null as EstadoFila | null, anoAtual, backendOk: false };
  }
}

type ResultadoAcao = { ok?: string; erro?: string };

export async function action({ request }: Route.ActionArgs): Promise<ResultadoAcao> {
  exigirPainel(request);
  exigirMesmaOrigemPainel(request);
  const f = await lerFormulario(request);
  const intent = campo(f, "intent");
  try {
    if (intent === "cancelar") {
      await cancelarTarefa(Number(campo(f, "id")));
      return { ok: "Tarefa cancelada." };
    }
    if (intent === "limpar") {
      await limparHistorico();
      return { ok: "Histórico limpo." };
    }
    const tipo = campo(f, "tipo") as TipoCarga;
    const de = Number(campo(f, "de"));
    const ateTexto = campo(f, "ate").trim();
    const ate = ateTexto ? Number(ateTexto) : de;
    const forcar = campo(f, "forcar") === "on";
    if (!TIPOS.includes(tipo) || !inteiroPositivo(de) || !inteiroPositivo(ate)) return { erro: "Parâmetros inválidos." };
    const inicio = Math.min(de, ate);
    const fim = Math.max(de, ate);
    if (fim - inicio + 1 > MAX_INTERVALO) return { erro: `Intervalo muito grande (máximo ${MAX_INTERVALO}).` };
    let enfileirados = 0;
    for (let v = inicio; v <= fim; v++) {
      const r = await enfileirarCarga(tipo, v, forcar);
      if (r.aceito) enfileirados++;
    }
    if (enfileirados === 0) return { erro: "O backend recusou os parâmetros." };
    return {
      ok:
        inicio === fim
          ? `Enfileirado: ${rotuloTipo(tipo)} ${inicio}.`
          : `Enfileirados: ${rotuloTipo(tipo)} ${inicio}–${fim} (${enfileirados} tarefas).`,
    };
  } catch {
    return { erro: "Não foi possível falar com o backend. Ele está no ar?" };
  }
}

export default function PainelCargas({ loaderData, actionData }: Route.ComponentProps) {
  const { fila, anoAtual, backendOk } = loaderData;
  const revalidator = useRevalidator();
  const ativa = !!fila && (!!fila.executando || fila.pendentes.length > 0);

  // Progresso ao vivo (melhoria com JS; sem JS, recarregue): enquanto houver tarefa rodando ou na fila, revalida.
  useEffect(() => {
    if (!ativa) return;
    const id = setInterval(() => {
      if (revalidator.state === "idle") revalidator.revalidate();
    }, 2000);
    return () => clearInterval(id);
  }, [ativa, revalidator]);

  return (
    <>
      <MetaPagina titulo="Cargas de dados" indexar={false} />
      <div className="flex flex-col gap-8">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold">Cargas de dados</h1>
            <p className="mt-1 text-sm suave">
              Enfileire cargas da Câmara; elas rodam uma de cada vez, com o progresso de cada etapa ao vivo.
            </p>
          </div>
          {ativa && (
            <span className="chip">
              <Ponto tom="exec" pulsa /> {revalidator.state !== "idle" ? "atualizando…" : "ao vivo"}
            </span>
          )}
        </div>

        {!backendOk && <Aviso tom="erro">Não foi possível falar com o backend. Confira se a API está no ar.</Aviso>}
        {actionData?.erro && <Aviso tom="erro">{actionData.erro}</Aviso>}
        {actionData?.ok && <Aviso tom="ok">{actionData.ok}</Aviso>}

        <Enfileirar anoAtual={anoAtual} />

        {fila?.executando ? (
          <Execucao tarefa={fila.executando} />
        ) : (
          <section className="cartao p-5 text-sm suave">Nenhuma carga em execução.</section>
        )}

        {fila && fila.pendentes.length > 0 && <Pendentes tarefas={fila.pendentes} />}

        {fila && <Historico tarefas={fila.concluidas} />}
      </div>
    </>
  );
}

// ---- Enfileirar ----

function Enfileirar({ anoAtual }: { anoAtual: number }) {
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
          <input type="number" name="de" defaultValue={anoAtual} required className="campo" />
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
        para um intervalo (ex.: de 2019 a {anoAtual}) — uma tarefa por ano. Para um banco vazio: carregue os{" "}
        <strong>cadastros</strong> (legislatura 57) e depois os <strong>anos</strong>. “Forçar” recarrega mesmo sem
        mudança no arquivo.
      </p>
    </section>
  );
}

// ---- Execução (com etapas ao vivo) ----

function Execucao({ tarefa }: { tarefa: Tarefa }) {
  const etapas = nivelarEtapas(tarefa);
  const feitas = etapas.filter((e) => e.estado === "feito").length;
  const total = etapas.length;
  const pct = total ? Math.round((feitas / total) * 100) : 0;
  return (
    <section className="cartao overflow-hidden">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 p-5 dark:border-slate-800">
        <div className="flex items-center gap-2.5">
          <Ponto tom="exec" pulsa />
          <span className="font-semibold">{tarefa.descricao}</span>
          <ChipSituacao situacao={tarefa.situacao} />
        </div>
        <span className="text-sm suave tabular-nums">
          {feitas} de {total} etapas · {pct}%
        </span>
      </div>
      <div className="h-1.5 w-full bg-slate-100 dark:bg-slate-800">
        <div className="h-full bg-marca-600 transition-all dark:bg-marca-400" style={{ width: `${pct}%` }} />
      </div>
      <ol className="divide-y divide-slate-100 dark:divide-slate-800">
        {etapas.map((e) => (
          <li key={e.recurso} className="flex items-center gap-3 px-5 py-2.5">
            <EtapaIcone estado={e.estado} situacao={e.etapa?.situacao} />
            <span className="flex-1 text-sm">{rotuloRecurso(e.recurso)}</span>
            {e.etapa ? (
              <>
                <span className="text-xs suave tabular-nums">{numero(e.etapa.linhasGravadas)} gravadas</span>
                <SituacaoEtapaTag situacao={e.etapa.situacao} />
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

function Pendentes({ tarefas }: { tarefas: Tarefa[] }) {
  return (
    <section>
      <h2 className="rotulo mb-2">Na fila ({tarefas.length})</h2>
      <ul className="flex flex-col gap-2">
        {tarefas.map((t, i) => (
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

function Historico({ tarefas }: { tarefas: Tarefa[] }) {
  return (
    <section>
      <div className="mb-2 flex items-center justify-between">
        <h2 className="rotulo">Histórico</h2>
        {tarefas.length > 0 && (
          <Form method="post">
            <input type="hidden" name="intent" value="limpar" />
            <button type="submit" className="link text-xs">
              Limpar
            </button>
          </Form>
        )}
      </div>
      {tarefas.length === 0 ? (
        <p className="text-sm suave">Nenhuma tarefa terminada nesta sessão.</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {tarefas.map((t) => (
            <li key={t.id} className="cartao">
              <details>
                <summary className="flex cursor-pointer list-none items-center gap-3 px-4 py-3">
                  <Ponto tom={tomDaTarefa(t.situacao)} />
                  <span className="flex-1 text-sm font-medium">{t.descricao}</span>
                  <ChipSituacao situacao={t.situacao} />
                  <span className="text-xs suave">{t.etapas.length} etapas</span>
                </summary>
                <div className="border-t border-slate-100 px-4 py-2 dark:border-slate-800">
                  {t.erro && <p className="py-1 text-sm text-red-700 dark:text-red-300">Erro: {t.erro}</p>}
                  <ul className="flex flex-col">
                    {t.etapas.map((e) => (
                      <li key={e.recurso} className="flex items-center gap-3 py-1.5 text-sm">
                        <SituacaoEtapaTag situacao={e.situacao} />
                        <span className="flex-1">{rotuloRecurso(e.recurso)}</span>
                        <span className="text-xs suave tabular-nums">
                          {numero(e.linhasGravadas)} / {numero(e.linhasLidas)}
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

type EstadoEtapa = { recurso: string; etapa: Etapa | null; estado: "feito" | "executando" | "pendente" };

/** Casa as etapas esperadas do tipo com as já concluídas, para um checklist ao vivo. */
function nivelarEtapas(t: Tarefa): EstadoEtapa[] {
  const esperados = PASSOS[t.tipo] ?? [];
  const feitos = new Map(t.etapas.map((e) => [e.recurso, e] as const));
  const extras = t.etapas.map((e) => e.recurso).filter((r) => !esperados.includes(r));
  const ordem = [...esperados, ...extras];
  let marcouExecutando = false;
  return ordem.map((recurso): EstadoEtapa => {
    const etapa = feitos.get(recurso) ?? null;
    if (etapa) return { recurso, etapa, estado: "feito" };
    if (t.situacao === "EXECUTANDO" && !marcouExecutando) {
      marcouExecutando = true;
      return { recurso, etapa: null, estado: "executando" };
    }
    return { recurso, etapa: null, estado: "pendente" };
  });
}

function EtapaIcone({ estado, situacao }: { estado: "feito" | "executando" | "pendente"; situacao?: SituacaoEtapa }) {
  if (estado === "executando") return <Ponto tom="exec" pulsa />;
  if (estado === "pendente") return <Ponto tom="pendente" />;
  return <Ponto tom={tomDaEtapa(situacao)} />;
}

function Ponto({ tom, pulsa }: { tom: Tom; pulsa?: boolean }) {
  return <span className={`inline-block size-2.5 shrink-0 rounded-full ${COR_PONTO[tom]} ${pulsa ? "animate-pulse" : ""}`} aria-hidden />;
}

function SituacaoEtapaTag({ situacao }: { situacao: SituacaoEtapa }) {
  return <span className={`text-xs font-medium ${COR_TEXTO[tomDaEtapa(situacao)]}`}>{ROTULO_ETAPA[situacao]}</span>;
}

function ChipSituacao({ situacao }: { situacao: Tarefa["situacao"] }) {
  const tom = tomDaTarefa(situacao);
  return <span className={`chip ${COR_TEXTO[tom]}`}>{ROTULO_TAREFA[situacao]}</span>;
}

function Aviso({ tom, children }: { tom: "ok" | "erro"; children: React.ReactNode }) {
  const cor =
    tom === "ok"
      ? "bg-marca-50 text-marca-800 dark:bg-marca-950/60 dark:text-marca-200"
      : "bg-red-50 text-red-800 dark:bg-red-950/60 dark:text-red-200";
  return <p className={`rounded-lg px-3 py-2 text-sm ${cor}`}>{children}</p>;
}

// ---- Tons, rótulos, formatação ----

type Tom = "ok" | "neutro" | "aviso" | "erro" | "exec" | "pendente";

const COR_PONTO: Record<Tom, string> = {
  ok: "bg-marca-600 dark:bg-marca-400",
  neutro: "bg-slate-400",
  aviso: "bg-ouro-500",
  erro: "bg-red-500",
  exec: "bg-destaque-500",
  pendente: "bg-slate-300 dark:bg-slate-600",
};

const COR_TEXTO: Record<Tom, string> = {
  ok: "text-marca-700 dark:text-marca-300",
  neutro: "suave",
  aviso: "text-ouro-700 dark:text-ouro-300",
  erro: "text-red-700 dark:text-red-300",
  exec: "text-destaque-700 dark:text-destaque-300",
  pendente: "suave",
};

function tomDaEtapa(s?: SituacaoEtapa): Tom {
  switch (s) {
    case "CONCLUIDA": return "ok";
    case "SEM_MUDANCAS": return "neutro";
    case "INDISPONIVEL": return "aviso";
    case "FALHOU":
    case "RECUSADA": return "erro";
    default: return "pendente";
  }
}

function tomDaTarefa(s: Tarefa["situacao"]): Tom {
  switch (s) {
    case "CONCLUIDA": return "ok";
    case "EXECUTANDO": return "exec";
    case "FALHOU": return "erro";
    case "CANCELADA": return "neutro";
    default: return "pendente";
  }
}

const ROTULO_ETAPA: Record<SituacaoEtapa, string> = {
  CONCLUIDA: "concluída",
  SEM_MUDANCAS: "sem mudança",
  INDISPONIVEL: "indisponível",
  FALHOU: "falhou",
  RECUSADA: "recusada",
};

const ROTULO_TAREFA: Record<Tarefa["situacao"], string> = {
  PENDENTE: "pendente",
  EXECUTANDO: "em execução",
  CONCLUIDA: "concluída",
  FALHOU: "falhou",
  CANCELADA: "cancelada",
};

function rotuloTipo(t: TipoCarga): string {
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

function rotuloRecurso(recurso: string): string {
  const texto = recurso.replace(/_/g, " · ").replace(/\b\w/, (c) => c.toUpperCase());
  return texto;
}

function numero(n: number): string {
  return n.toLocaleString("pt-BR");
}

function inteiroPositivo(n: number): boolean {
  return Number.isInteger(n) && n > 0;
}

export { ErrorBoundary } from "~/lib/rota";
