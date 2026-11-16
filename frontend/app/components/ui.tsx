import { useEffect, useId, useRef, useState, type ComponentType, type ReactNode, type SVGProps } from "react";
import { Link, useLocation } from "react-router";
import { DEFINITIONS, type MetricKey, type Definition } from "~/lib/metricas";
import { number, percentage } from "~/lib/formato";
import type { Indicator, VotingOutcome } from "~/types/comum";
import { RESULT_LABEL } from "~/lib/votacao";
import { IconAlert, IconChevron, IconCopy, IconClose, IconInfo, IconPlus, IconArrow } from "./icones";
import { sectionFromPath } from "./layout";

// ---------------------------------------------------------------- estrutura da página

/**
 * Barra da página, presa ao topo da coluna do conteúdo: à esquerda, o caminho de volta (a página-mãe, nunca a
 * própria página, cujo nome já está no título logo abaixo); à direita, as ações da página numa linha só (a principal
 * primeiro). Sem caminho de volta e sem ações, a barra não aparece.
 */
export function PageBar({ voltar: goBack, acoes: actions }: { voltar?: { href: string; texto: string } | null; acoes?: ReactNode }) {
  if (!goBack && !actions) return null;
  return (
    <div className="barra-pagina">
      <div className="min-w-0 flex-1">
        {goBack && (
          <Link to={goBack.href} className="suave inline-flex items-center gap-1 text-sm whitespace-nowrap hover:underline">
            <IconChevron lado="esquerda" className="size-4" />
            {goBack.texto}
          </Link>
        )}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-3">{actions}</div>}
    </div>
  );
}

/**
 * Cabeçalho das páginas: a barra da página (caminho de volta e ações) e, abaixo, o título. O caminho de volta é
 * `voltar` ou, numa página dentro de uma seção do menu, a seção (em /deputados/123, "Deputados").
 */
export function PageTitle({
  titulo: title,
  descricao: description,
  sobretitulo: overline,
  acoes: actions,
  voltar: goBack,
}: {
  titulo: ReactNode;
  descricao?: ReactNode;
  sobretitulo?: ReactNode;
  acoes?: ReactNode;
  voltar?: { href: string; texto: string };
}) {
  const { pathname } = useLocation();
  const section = sectionFromPath(pathname);
  const parent = goBack ?? (section && section.href !== pathname ? { href: section.href, texto: section.titulo } : null);
  return (
    <>
      <PageBar voltar={parent} acoes={actions} />
      <div className="mb-6 min-w-0">
        {overline && <div className="rotulo mb-1">{overline}</div>}
        <h1 className="text-2xl font-semibold tracking-tight text-balance sm:text-3xl">{title}</h1>
        {description && <div className="suave mt-3 max-w-3xl text-pretty">{description}</div>}
      </div>
    </>
  );
}

export function Section({
  titulo: title,
  descricao: description,
  acoes: actions,
  children,
  className = "",
  id,
}: {
  titulo?: ReactNode;
  descricao?: ReactNode;
  acoes?: ReactNode;
  children: ReactNode;
  className?: string;
  id?: string;
}) {
  return (
    <section id={id} className={`cartao p-3 sm:p-6 ${className}`}>
      {(title || actions) && (
        <div className="mb-4 flex flex-wrap items-start justify-between gap-2">
          <div>
            {title && <h2 className="text-base font-semibold">{title}</h2>}
            {description && <div className="suave mt-0.5 text-sm">{description}</div>}
          </div>
          {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
        </div>
      )}
      {children}
    </section>
  );
}

// ---------------------------------------------------------------- métricas

/** Número de resumo dentro de um <dl>: rótulo, valor em destaque e detalhe opcional. */
export function SummaryNumber({ rotulo: label, valor: value, detalhe: detail }: { rotulo: ReactNode; valor: string; detalhe?: ReactNode }) {
  return (
    <div>
      <dt className="suave">{label}</dt>
      <dd className="text-lg font-semibold tabular-nums">{value}</dd>
      {detail && <dd className="suave text-xs">{detail}</dd>}
    </div>
  );
}

/** Botão "como é calculado" que abre um painel com a definição, a fonte e as ressalvas. */
export function HowWeCalculate({ metrica: metric, periodo: period }: { metrica: MetricKey | Definition; periodo?: string }) {
  const def: Definition = typeof metric === "string" ? DEFINITIONS[metric] : metric;
  const id = useId().replace(/:/g, "");
  return (
    <>
      <button
        type="button"
        popoverTarget={`como-${id}`}
        className="rounded-full p-0.5 text-slate-400 hover:text-destaque-600 dark:hover:text-destaque-300"
        title="Como é calculado"
      >
        <IconInfo className="size-4" />
        <span className="sr-only">Como é calculado: {def.titulo}</span>
      </button>
      <div id={`como-${id}`} popover="auto" role="dialog" aria-labelledby={`como-${id}-titulo`} className="ajuda w-[min(34rem,100vw)] sm:w-[min(34rem,calc(100vw-2rem))]">
        <header className="flex items-start gap-3 px-6 pt-6">
          <span className="grid size-9 shrink-0 place-items-center rounded-full bg-marca-100 text-marca-700 dark:bg-marca-900/60 dark:text-marca-300">
            <IconInfo className="size-4.5" />
          </span>
          <div className="min-w-0 flex-1">
            <div className="rotulo">Como é calculado</div>
            <h3 id={`como-${id}-titulo`} className="mt-0.5 text-lg leading-snug font-semibold text-balance">
              {def.titulo}
            </h3>
          </div>
          <button
            type="button"
            popoverTarget={`como-${id}`}
            popoverTargetAction="hide"
            className="-mt-1 -mr-2 rounded-full p-2 text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
          >
            <IconClose className="size-4" />
            <span className="sr-only">Fechar</span>
          </button>
        </header>

        <div className="space-y-4 px-6 pt-3 pb-6">
          <p className="text-[0.9375rem] leading-relaxed text-pretty">{def.definicao}</p>

          <dl className="grid gap-px overflow-hidden rounded-lg border border-slate-200 bg-slate-200 text-sm dark:border-slate-700 dark:bg-slate-700">
            {period && (
              <div className="grid gap-0.5 bg-slate-50 px-3 py-2 sm:grid-cols-[6rem_1fr] sm:gap-3 dark:bg-slate-900">
                <dt className="suave font-medium">Período</dt>
                <dd>{period}</dd>
              </div>
            )}
            <div className="grid gap-0.5 bg-slate-50 px-3 py-2 sm:grid-cols-[6rem_1fr] sm:gap-3 dark:bg-slate-900">
              <dt className="suave font-medium">Fonte</dt>
              <dd className="text-pretty">{def.fonte}</dd>
            </div>
          </dl>

          {def.ressalvas && def.ressalvas.length > 0 && (
            <section className="rounded-lg border-l-4 border-amber-400 bg-amber-50 py-2.5 pr-3 pl-3 text-sm text-amber-950 dark:border-amber-500 dark:bg-amber-950/40 dark:text-amber-100">
              <h4 className="flex items-center gap-1.5 font-semibold">
                <IconAlert className="size-3.5" /> Ressalvas
              </h4>
              <ul className="mt-1.5 list-disc space-y-1 pl-5 leading-snug marker:text-amber-500">
                {def.ressalvas.map((r) => (
                  <li key={r}>{r}</li>
                ))}
              </ul>
            </section>
          )}
        </div>

        <footer className="flex items-center justify-between gap-3 border-t border-slate-200 bg-slate-50/80 px-6 py-3 text-sm dark:border-slate-700 dark:bg-slate-950/40">
          <span className="suave">Regras de todas as métricas</span>
          <Link to="/sobre#metodologia" className="link inline-flex items-center gap-1">
            Metodologia <IconArrow className="size-3.5" />
          </Link>
        </footer>
      </div>
    </>
  );
}

/** Cartão com valor grande, rótulo, comparação e o "como é calculado". */
export function MetricCard({
  rotulo: label,
  valor: value,
  detalhe: detail,
  comparacoes: comparisons = [],
  metrica: metric,
  periodo: period,
  aviso: warning,
  className = "",
  tituloComparacoes: comparisonsTitle,
  grafico: chart,
}: {
  rotulo: string;
  valor: ReactNode;
  detalhe?: ReactNode;
  comparacoes?: { rotulo: string; valor: ReactNode }[];
  metrica?: MetricKey;
  periodo?: string;
  aviso?: string;
  className?: string;
  /** Título curto acima das comparações (ex.: "Medianas"), para os rótulos caberem em cartões estreitos. */
  tituloComparacoes?: string;
  /** Gráfico de comparação (ex.: ComparacaoMetrica), entre o valor e as comparações. */
  grafico?: ReactNode;
}) {
  return (
    <div className={`cartao flex flex-col p-3 sm:p-6 ${className}`}>
      <div className="flex items-start justify-between gap-2">
        <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{label}</span>
        {metric && <HowWeCalculate metrica={metric} periodo={period} />}
      </div>
      <div className="mt-1 text-2xl font-semibold tracking-tight tabular-nums">{value}</div>
      {detail && <div className="suave text-xs tabular-nums">{detail}</div>}
      {chart}
      {comparisons.length > 0 && (
        <dl className="mt-3 space-y-0.5 border-t border-slate-200 pt-3 text-xs dark:border-slate-700">
          {comparisonsTitle && <div className="rotulo pb-1 text-[11px]">{comparisonsTitle}</div>}
          {comparisons.map((c) => (
            <div key={c.rotulo} className="flex justify-between gap-2">
              <dt className="suave">{c.rotulo}</dt>
              <dd className="font-medium tabular-nums">{c.valor}</dd>
            </div>
          ))}
        </dl>
      )}
      {warning && <Caveat className="mt-2">{warning}</Caveat>}
    </div>
  );
}

/**
 * "87,3%" com a base ("412 de 472") na dica. Com base pequena, o valor fica esmaecido e a base aparece ao lado num
 * selo neutro ("n = 1"): um percentual de poucas ocorrências muda muito com uma só.
 */
export function IndicatorValue({ indicador: indicator, minimo: min = 20 }: { indicador: Indicator; minimo?: number }) {
  if (indicator.percentual == null) return <span className="suave">sem dados</span>;
  const small = indicator.total < min;
  return (
    <span className="inline-flex flex-wrap items-baseline gap-x-2 whitespace-nowrap" title={`${number(indicator.parte)} de ${number(indicator.total)}`}>
      <span className={small ? "text-slate-500 dark:text-slate-400" : undefined}>{percentage(indicator.percentual)}</span>
      {small && (
        <span className="rounded-md bg-slate-100 px-1.5 py-0.5 align-middle text-xs font-medium text-slate-600 tabular-nums dark:bg-slate-800 dark:text-slate-300">
          <span aria-hidden="true">n = {number(indicator.total)}</span>
          <span className="sr-only">, calculado sobre só {number(indicator.total)}</span>
        </span>
      )}
    </span>
  );
}

export function indicatorBase(indicator: Indicator) {
  return indicator.percentual == null ? undefined : `${number(indicator.parte)} de ${number(indicator.total)}`;
}

/** Aviso discreto sobre uma limitação da métrica ou dos dados. */
export function Caveat({ children, className = "" }: { children: ReactNode; className?: string }) {
  return (
    <p className={`flex items-start gap-1.5 text-xs text-amber-800 dark:text-amber-300 ${className}`}>
      <IconAlert className="mt-px size-3.5" />
      <span>{children}</span>
    </p>
  );
}

// ---------------------------------------------------------------- pequenos elementos

export function Badge({ children, tom: tone = "neutro" }: { children: ReactNode; tom?: "neutro" | "destaque" | "aviso" }) {
  const colors = {
    neutro: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
    destaque: "bg-destaque-50 text-destaque-800 dark:bg-destaque-950 dark:text-destaque-200",
    aviso: "bg-amber-50 text-amber-900 dark:bg-amber-950/50 dark:text-amber-200",
  };
  return (
    <span className={`inline-flex items-center rounded-md px-1.5 py-0.5 text-xs font-medium whitespace-nowrap ${colors[tone]}`}>
      {children}
    </span>
  );
}

/** Resultado de votação, sem vermelho/verde. Sem resultado conhecido, nenhum selo. */
export function ResultBadge({ resultado: result }: { resultado: VotingOutcome | null }) {
  if (result == null) return null;
  return <Badge tom={result === "APROVADA" ? "destaque" : "neutro"}>{RESULT_LABEL[result]}</Badge>;
}

/** Copia um texto; sem acesso à área de transferência, mostra o texto para copiar à mão. */
export async function copyText(value: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(value);
    return true;
  } catch {
    window.prompt("Copie:", value);
    return false;
  }
}

/** Copia o endereço da página. */
export const copyAddress = () => copyText(window.location.href);

/** Botão de copiar. Sem `valor`, copia o endereço da página. */
export function CopyText({
  valor: value,
  texto: text = "Copiar link desta pesquisa",
  copiado: copiedText = "Link copiado",
  className = "botao",
}: {
  valor?: string;
  texto?: string;
  copiado?: string;
  className?: string;
}) {
  const [copied, setCopied] = useState(false);
  return (
    <button
      type="button"
      className={className}
      onClick={async () => {
        if (await (value == null ? copyAddress() : copyText(value))) {
          setCopied(true);
          setTimeout(() => setCopied(false), 2000);
        }
      }}
    >
      <IconCopy />
      <span aria-live="polite">{copied ? copiedText : text}</span>
    </button>
  );
}

export const CopyLink = ({ texto: text }: { texto?: string }) => <CopyText texto={text} />;

/**
 * Menu "⋯" com as ações secundárias de uma página. Um <details>: abre sem JavaScript; com ele, fecha ao clicar fora,
 * com Esc e depois de escolher um item.
 */
export function ActionsMenu({ children, rotulo: label = "Mais ações" }: { children: ReactNode; rotulo?: string }) {
  const menu = useRef<HTMLDetailsElement>(null);
  useEffect(() => {
    const close = (e: Event) => {
      const m = menu.current;
      if (!m?.open) return;
      const target = e.target as Element;
      if (e instanceof KeyboardEvent ? e.key === "Escape" : !m.contains(target) || target.closest("a, button")) m.open = false;
    };
    document.addEventListener("click", close);
    document.addEventListener("keydown", close);
    return () => {
      document.removeEventListener("click", close);
      document.removeEventListener("keydown", close);
    };
  }, []);
  return (
    <details ref={menu} className="relative">
      <summary className="botao list-none px-2 [&::-webkit-details-marker]:hidden" title={label}>
        <IconPlus />
        <span className="sr-only">{label}</span>
      </summary>
      <div className="absolute top-full right-0 z-30 mt-1 flex w-64 flex-col gap-0.5 rounded-xl border border-slate-200 bg-white p-1 shadow-xl dark:border-slate-700 dark:bg-slate-900">
        {children}
      </div>
    </details>
  );
}

/** Abas como links (cada aba é uma URL própria, então funcionam sem JavaScript e podem ser compartilhadas). */
/** Abas de navegação entre páginas irmãs. vertical: lista em coluna (menu lateral), em vez da linha com sublinhado. */
export function Tabs({
  abas: tabs,
  vertical = false,
}: {
  vertical?: boolean;
  abas: { href: string; titulo: string; ativa: boolean; icone?: ComponentType<SVGProps<SVGSVGElement>> }[];
}) {
  if (vertical) {
    return (
      <nav aria-label="Abas">
        <ul className="cartao flex flex-col gap-0.5 p-1.5">
          {tabs.map((a) => (
            <li key={a.href}>
              <Link
                to={a.href}
                preventScrollReset
                aria-current={a.ativa ? "page" : undefined}
                className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                  a.ativa
                    ? "bg-marca-50 text-marca-800 shadow-[inset_3px_0_0_var(--color-marca-600)] dark:bg-marca-900/40 dark:text-marca-200 dark:shadow-[inset_3px_0_0_var(--color-marca-400)]"
                    : "text-slate-600 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                }`}
              >
                {a.icone && <a.icone className={a.ativa ? "" : "opacity-80"} />}
                {a.titulo}
              </Link>
            </li>
          ))}
        </ul>
      </nav>
    );
  }
  return (
    <nav aria-label="Abas" className="-mx-3 overflow-x-auto px-3 sm:mx-0 sm:px-0">
      <ul className="flex gap-1 border-b border-slate-200 dark:border-slate-700">
        {tabs.map((a) => (
          <li key={a.href}>
            <Link
              to={a.href}
              preventScrollReset
              aria-current={a.ativa ? "page" : undefined}
              className={`-mb-px inline-flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm font-medium whitespace-nowrap ${
                a.ativa
                  ? "border-marca-600 text-marca-800 dark:border-marca-300 dark:text-marca-200"
                  : "border-transparent text-slate-600 hover:border-slate-300 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
              }`}
            >
              {a.icone && <a.icone className={a.ativa ? "" : "opacity-80"} />}
              {a.titulo}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}

export function Skeleton({ className = "" }: { className?: string }) {
  return (
    <div
      aria-hidden="true"
      className={`rounded-lg bg-slate-200 dark:bg-slate-800 ${className}`}
      style={{ animation: "pulso 1.5s ease-in-out infinite" }}
    />
  );
}

/** Texto longo que começa recolhido. */
export function CollapsibleText({ texto: text, linhas: rows = 3 }: { texto: string; linhas?: 2 | 3 | 4 }) {
  const [isOpen, setIsOpen] = useState(false);
  const clamp = { 2: "line-clamp-2", 3: "line-clamp-3", 4: "line-clamp-4" }[rows];
  const lengthy = text.length > 220;
  return (
    <div>
      <p className={`text-sm whitespace-pre-line ${!isOpen && lengthy ? clamp : ""}`}>{text}</p>
      {lengthy && (
        <button type="button" className="link mt-1 text-sm" onClick={() => setIsOpen((a) => !a)}>
          {isOpen ? "Mostrar menos" : "Mostrar tudo"}
        </button>
      )}
    </div>
  );
}
