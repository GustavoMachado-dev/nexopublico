/**
 * Source status (the Chamber): the site always serves from its own database; these components say whether the
 * Chamber is responding, how recent the displayed data is, whether any data load was rejected and which years are
 * still being loaded. The status always comes with an icon and text, never color alone.
 *
 * @module ~/components/source
 * @layer presentation
 */
import { Link } from "react-router";
import { IconAlert, IconOk, IconClock } from "./icons";
import { instant, number, plural, yearList } from "~/lib/format";
import { resourceName } from "~/lib/resources";
import type { TargetState, PendingItem, SourceStatus } from "~/types/references";

const STATES: Record<TargetState["estado"], { text: string; tone: string; Icon: typeof IconOk }> = {
  ONLINE: {
    text: "No ar",
    tone: "text-emerald-700 dark:text-emerald-400",
    Icon: IconOk,
  },

  LENTA: {
    text: "Lenta",
    tone: "text-amber-700 dark:text-amber-400",
    Icon: IconClock,
  },

  INSTAVEL: {
    text: "Instável",
    tone: "text-amber-700 dark:text-amber-400",
    Icon: IconAlert,
  },

  FORA: {
    text: "Fora do ar",
    tone: "text-red-700 dark:text-red-400",
    Icon: IconAlert,
  },

  SEM_DADOS: {
    text: "Sem verificação recente",
    tone: "text-slate-600 dark:text-slate-400",
    Icon: IconClock,
  },
};

/** There is something that readers of the data need to know right now. */
export function hasProblem(f: SourceStatus) {
  return f.arquivos.estado === "FORA" || f.api.estado === "FORA" || f.recusas.length > 0 || missingYears(f).length > 0;
}

/** Years the database does not have yet (the backend's automatic repair is loading them); empty when complete. */
function missingYears(f: SourceStatus): number[] {
  return f.anosFaltando ?? [];
}

interface StateProps {
  state: TargetState["estado"];
  className?: string;
}

/** Displays the status of a source with an appropriate icon and text. */
function State({ state, className = "" }: StateProps) {
  const { text, tone, Icon } = STATES[state];

  return (
    <span className={`inline-flex items-center gap-1 font-medium ${tone} ${className}`}>
      <Icon className="size-3.5" aria-hidden="true" />
      {text}
    </span>
  );
}

/** The footer shows the Chamber only when it matters: slowness, instability, outage or a rejected data load. */
export function sourceDeservesNotice(f: SourceStatus) {
  const state = worst(f.api.estado, f.arquivos.estado);
  return (state !== "ONLINE" && state !== "SEM_DADOS") || f.recusas.length > 0;
}

interface SourceIndicatorProps {
  source: SourceStatus;
}

/** A single line in the footer, when sourceDeservesNotice. */
export function SourceIndicator({ source }: SourceIndicatorProps) {
  return (
    <Link to="/sobre#fonte" className="inline-flex flex-wrap items-center gap-x-1.5 hover:underline">
      Câmara: <State state={worst(source.api.estado, source.arquivos.estado)} />
      {source.arquivos.publicadoEm && <span>· arquivos publicados em {instant(source.arquivos.publicadoEm)}</span>}
    </Link>
  );
}

interface SourceNoticeProps {
  source: SourceStatus;
}

/** Notice at the top of the pages, only when the Chamber is down, some data load was rejected or years are missing. */
export function SourceNotice({ source }: SourceNoticeProps) {
  if (!hasProblem(source)) return null;
  const outside = source.arquivos.estado === "FORA" ? source.arquivos : source.api.estado === "FORA" ? source.api : null;
  const missing = missingYears(source);

  return (
    <div
      role="status"
      className="flex gap-3 rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-100"
    >
      <IconAlert className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
      <div className="space-y-1">
        {outside && (
          <p>
            <span className="font-semibold">A Câmara não responde{outside.desde ? ` desde ${instant(outside.desde)}` : ""}.</span> O site continua
            funcionando com a base própria, com dados atualizados até {instant(source.dadosAtualizadosEm)}.
          </p>
        )}
        {missing.length > 0 && (
          <p>
            <span className="font-semibold">Dados em atualização.</span>{" "}
            {missing.length === 1
              ? `O ano de ${missing[0]} ainda está sendo carregado`
              : `Os anos de ${yearList(missing)} ainda estão sendo carregados`}{" "}
            da Câmara; até lá, as páginas e os totais desse período podem aparecer vazios ou incompletos.
          </p>
        )}
        {source.recusas.length > 0 && (
          <p>
            <span className="font-semibold">
              {source.recusas.length === 1
                ? `O arquivo de ${resourceName(source.recusas[0].recurso).toLowerCase()}${source.recusas[0].ano ? ` de ${source.recusas[0].ano}` : ""} chegou num formato inesperado.`
                : `${plural(source.recusas.length, "arquivo", "arquivos")} da Câmara chegaram num formato inesperado.`}
            </span>{" "}
            A atualização foi recusada para não gravar dados errados; o site mostra os dados da última carga válida
            {source.recusas.length === 1 && source.recusas[0].ultimaBoaEm ? `, de ${instant(source.recusas[0].ultimaBoaEm)}` : ""}.
          </p>
        )}
        <Link to="/sobre#fonte" className="font-medium underline underline-offset-2">
          Detalhes
        </Link>
      </div>
    </div>
  );
}

interface SourceCardProps {
  source: SourceStatus;
}

/** Full panel, on the Sobre (about) page. */
export function SourceCard({ source }: SourceCardProps) {
  return (
    <div className="space-y-5">
      <p className="text-sm leading-relaxed">
        As páginas são respondidas a partir da base própria do projeto, atualizada periodicamente com os dados da Câmara. Em caso de indisponibilidade
        da fonte, o site mantém os últimos dados válidos.
      </p>
      <div className="grid gap-3 md:grid-cols-2">
        <Target title="Portal de arquivos em massa" description="Origem de quase todos os dados do site." target={source.arquivos} />
        <Target title="API de Dados Abertos" description="Usada para proposições pedidas que ainda não estão na base." target={source.api} />
      </div>
      <p className="text-sm">
        Dados exibidos atualizados até <span className="font-semibold tabular-nums">{instant(source.dadosAtualizadosEm)}</span> (última carga
        concluída).
      </p>
      {source.recusas.length > 0 && (
        <PendingList
          title="Atualizações recusadas"
          description="O arquivo não passou na validação e nada dele foi gravado. Os dados desses conjuntos param na última carga válida."
          items={source.recusas}
        />
      )}
      {source.avisos.length > 0 && (
        <PendingList
          title="Mudanças de formato sem impacto"
          description="O cabeçalho do arquivo mudou, mas as colunas usadas continuam lá; a carga foi concluída."
          items={source.avisos}
        />
      )}
      {source.recusas.length === 0 && source.avisos.length === 0 && (
        <p className="muted text-sm">Nenhuma atualização recusada e nenhuma mudança de formato nas últimas cargas.</p>
      )}
    </div>
  );
}

interface TargetProps {
  title: string;
  description: string;
  target: TargetState;
}

function Target({ title, description, target }: TargetProps) {
  return (
    <div className="rounded-lg border border-slate-200 p-4 dark:border-slate-700">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 className="text-sm font-semibold">{title}</h3>
        <State state={target.estado} className="text-sm" />
      </div>
      <p className="muted text-xs">{description}</p>
      <dl className="mt-3 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
        {target.desde && (
          <>
            <dt className="muted">Nesta situação desde</dt>
            <dd className="tabular-nums">{instant(target.desde)}</dd>
          </>
        )}
        <dt className="muted">Última verificação</dt>
        <dd className="tabular-nums">
          {instant(target.verificadoEm)}
          {target.latenciaMs != null && <span className="muted"> · {number(target.latenciaMs)} ms</span>}
        </dd>
        {target.estado !== "ONLINE" && (
          <>
            <dt className="muted">Última resposta válida</dt>
            <dd className="tabular-nums">{instant(target.respondeuEm)}</dd>
          </>
        )}
        {target.detalhe && (
          <>
            <dt className="muted">Problema</dt>
            <dd>{target.detalhe}</dd>
          </>
        )}
        {target.publicadoEm && (
          <>
            <dt className="muted">Publicação pela Câmara</dt>
            <dd className="tabular-nums">{instant(target.publicadoEm)}</dd>
          </>
        )}
      </dl>
    </div>
  );
}

interface PendingListProps {
  title: string;
  description: string;
  items: readonly PendingItem[];
}

function PendingList({ title, description, items }: PendingListProps) {
  return (
    <div>
      <h3 className="text-sm font-semibold">{title}</h3>
      <p className="muted mb-2 text-xs">{description}</p>
      <ul className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
        {items.map((p) => (
          <li key={`${p.recurso}-${p.ano}-${p.quando}`} className="py-2">
            <div className="font-medium">
              {resourceName(p.recurso)}
              {p.ano && ` ${p.ano}`}
              {p.motivo && <span className="muted font-normal"> · {p.motivo === "FORMATO" ? "formato" : "volume ou conteúdo"}</span>}
            </div>
            <div className="muted text-xs tabular-nums">
              em {instant(p.quando)}
              {p.motivo && ` · dados válidos até ${instant(p.ultimaBoaEm)}`}
            </div>
            {p.mensagem && <p className="mt-1 text-xs break-words">{p.mensagem}</p>}
          </li>
        ))}
      </ul>
    </div>
  );
}

/** The more severe of the two states, for the one-line summary. */
function worst(a: TargetState["estado"], b: TargetState["estado"]) {
  const order: TargetState["estado"][] = ["ONLINE", "SEM_DADOS", "LENTA", "INSTAVEL", "FORA"];
  return order.indexOf(a) >= order.indexOf(b) ? a : b;
}
