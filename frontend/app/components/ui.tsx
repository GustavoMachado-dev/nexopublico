/**
 * Generic interface building blocks: page bar and title, sections, metric cards and values, badges, caveats, copy
 * buttons, tabs, the actions menu, skeletons and collapsible text.
 *
 * @module ~/components/ui
 * @layer presentation
 */
import { createContext, useContext, useEffect, useId, useRef, useState, type ComponentType, type ReactNode, type SVGProps } from "react";
import { createPortal } from "react-dom";
import { Link, useLocation } from "react-router";
import { useHydrated } from "~/lib/use-hydrated";
import { DEFINITIONS, type MetricKey, type Definition } from "~/lib/metrics";
import { number, percentage } from "~/lib/format";
import type { Indicator, VotingOutcome } from "~/types/common";
import { RESULT_LABEL } from "~/lib/voting";
import { IconAlert, IconChevron, IconCopy, IconClose, IconInfo, IconPlus, IconArrow } from "./icons";
import { sectionFromPath } from "./layout";

// ---------------------------------------------------------------- page structure

interface PageBarProps {
  goBack?: { href: string; text: string } | null;
  actions?: ReactNode;
}

/**
 * Page bar, pinned to the top of the content column: on the left, the way back (the parent page, never the page
 * itself, whose name is already in the title right below); on the right, the page's actions on a single line (the
 * main one first). With no way back and no actions, the bar is not shown.
 */
export function PageBar({ goBack, actions }: PageBarProps) {
  if (!goBack && !actions) return null;

  return (
    <div className="page-bar">
      <div className="min-w-0 flex-1">
        {goBack && (
          <Link to={goBack.href} className="muted inline-flex items-center gap-1 text-sm whitespace-nowrap hover:underline">
            <IconChevron side="left" className="size-4" />
            {goBack.text}
          </Link>
        )}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-3">{actions}</div>}
    </div>
  );
}

interface PageTitleProps {
  title: ReactNode;
  description?: ReactNode;
  overline?: ReactNode;
  actions?: ReactNode;
  goBack?: { href: string; text: string };
}

/**
 * Page header: the page bar (way back and actions) and, below it, the title. The way back is `goBack` or, on a
 * page inside a menu section, that section (on /deputados/123, "Deputados").
 */
export function PageTitle({ title, description, overline, actions, goBack }: PageTitleProps) {
  const { pathname } = useLocation();
  const section = sectionFromPath(pathname);
  const parent = goBack ?? (section && section.href !== pathname ? { href: section.href, text: section.title } : null);

  return (
    <>
      <PageBar goBack={parent} actions={actions} />
      <div className="mb-6 min-w-0">
        {overline && <div className="label mb-1">{overline}</div>}
        <h1 tabIndex={-1} className="text-2xl font-semibold tracking-tight text-balance sm:text-3xl">
          {title}
        </h1>
        {description && <div className="muted mt-3 max-w-3xl text-pretty">{description}</div>}
      </div>
    </>
  );
}

interface SectionProps {
  title?: ReactNode;
  description?: ReactNode;
  actions?: ReactNode;
  children: ReactNode;
  className?: string;
  id?: string;
}

/** Titled section of a page, with optional description and actions, separated by the standard spacing. */
export function Section({ title, description, actions, children, className = "", id }: SectionProps) {
  return (
    <section id={id} className={`card p-3 sm:p-6 ${className}`}>
      {(title || actions) && (
        <div className="mb-4 flex flex-wrap items-start justify-between gap-2">
          <div>
            {title && <h2 className="text-base font-semibold">{title}</h2>}
            {description && <div className="muted mt-0.5 text-sm">{description}</div>}
          </div>
          {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
        </div>
      )}
      {children}
    </section>
  );
}

// ---------------------------------------------------------------- metrics

interface SummaryNumberProps {
  label: ReactNode;
  value: string;
  detail?: ReactNode;
}

/** Summary number inside a <dl>: label, highlighted value and optional detail. */
export function SummaryNumber({ label, value, detail }: SummaryNumberProps) {
  return (
    <div>
      <dt className="muted">{label}</dt>
      <dd className="text-lg font-semibold tabular-nums">{value}</dd>
      {detail && <dd className="muted text-xs">{detail}</dd>}
    </div>
  );
}

interface HowWeCalculateProps {
  metric: MetricKey | Definition;
  period?: string;
}

/**
 * "Como é calculado" (how it is calculated) button that opens a modal dialog with the definition, source and caveats.
 * The dialog is rendered at the end of <body>, never inside the heading, table header or paragraph that holds the
 * button. Without JavaScript, the button is a link to the methodology.
 */
export function HowWeCalculate({ metric, period }: HowWeCalculateProps) {
  const def: Definition = typeof metric === "string" ? DEFINITIONS[metric] : metric;
  const id = useId().replace(/:/g, "");
  const hydrated = useHydrated();
  const dialog = useRef<HTMLDialogElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  // p-1 around the 16 px icon: a 24 px target; the negative margin keeps the surrounding text where it was.
  const triggerClass =
    "-m-0.5 inline-flex rounded-full p-1 align-middle text-slate-500 hover:text-accent-600 dark:text-slate-400 dark:hover:text-accent-300";
  const name = <span className="sr-only">Como é calculado: {def.title}</span>;

  if (!hydrated) {
    return (
      <Link to="/sobre#metodologia" className={triggerClass} title="Como é calculado">
        <IconInfo className="size-4" />
        {name}
      </Link>
    );
  }

  return (
    <>
      <button
        ref={trigger}
        type="button"
        aria-haspopup="dialog"
        onClick={() => dialog.current?.showModal()}
        className={triggerClass}
        title="Como é calculado"
      >
        <IconInfo className="size-4" />
        {name}
      </button>
      {createPortal(
        <dialog
          ref={dialog}
          aria-labelledby={`como-${id}-titulo`}
          // The portal still bubbles React events to the button's ancestors (e.g. a sortable table header): stopped here.
          onClick={(e) => {
            e.stopPropagation();
            // A click on the backdrop lands on the dialog itself (it has no padding): closes, like a popover.
            if (e.target === e.currentTarget) e.currentTarget.close();
          }}
          onKeyDown={(e) => e.stopPropagation()}
          onClose={() => trigger.current?.focus()}
          className={[
            "m-auto max-h-[calc(100dvh-2rem)] w-full max-w-none overflow-y-auto rounded-2xl border border-slate-200 bg-white p-0 text-slate-900 sm:w-[min(34rem,calc(100vw-2rem))]",
            "shadow-[0_24px_48px_-12px_rgb(15_23_42/0.28),0_0_0_1px_rgb(15_23_42/0.04)] backdrop:bg-slate-900/45 backdrop:backdrop-blur-[3px]",
            "dark:border-slate-700 dark:bg-slate-900 dark:text-slate-100",
            // Phone: a sheet attached to the bottom of the screen.
            "max-sm:mx-0 max-sm:mt-auto max-sm:mb-0 max-sm:max-h-[85dvh] max-sm:rounded-b-none max-sm:border-x-0 max-sm:border-b-0",
            // Enter and exit: rises 8 px and fades in; display and overlay are discrete so the exit animates too.
            "translate-y-2 scale-98 opacity-0 transition-[opacity,translate,scale,display,overlay] transition-discrete duration-200 ease-out",
            "open:translate-y-0 open:scale-100 open:opacity-100 starting:open:translate-y-2 starting:open:scale-98 starting:open:opacity-0 motion-reduce:transition-none",
          ].join(" ")}
        >
          <header className="flex items-start gap-3 px-6 pt-6">
            <span className="grid size-9 shrink-0 place-items-center rounded-full bg-brand-100 text-brand-700 dark:bg-brand-900/60 dark:text-brand-300">
              <IconInfo className="size-4.5" />
            </span>
            <div className="min-w-0 flex-1">
              <div className="label">Como é calculado</div>
              <h2 id={`como-${id}-titulo`} className="mt-0.5 text-lg leading-snug font-semibold text-balance">
                {def.title}
              </h2>
            </div>
            {/* First focusable element: showModal() puts focus here. */}
            <button
              type="button"
              onClick={() => dialog.current?.close()}
              className="-mt-1 -mr-2 rounded-full p-2 text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
            >
              <IconClose className="size-4" />
              <span className="sr-only">Fechar</span>
            </button>
          </header>

          <div className="space-y-4 px-6 pt-3 pb-6">
            <p className="text-[0.9375rem] leading-relaxed text-pretty">{def.definition}</p>

            <dl className="grid gap-px overflow-hidden rounded-lg border border-slate-200 bg-slate-200 text-sm dark:border-slate-700 dark:bg-slate-700">
              {period && (
                <div className="grid gap-0.5 bg-slate-50 px-3 py-2 sm:grid-cols-[6rem_1fr] sm:gap-3 dark:bg-slate-900">
                  <dt className="muted font-medium">Período</dt>
                  <dd>{period}</dd>
                </div>
              )}
              <div className="grid gap-0.5 bg-slate-50 px-3 py-2 sm:grid-cols-[6rem_1fr] sm:gap-3 dark:bg-slate-900">
                <dt className="muted font-medium">Fonte</dt>
                <dd className="text-pretty">{def.source}</dd>
              </div>
            </dl>

            {def.caveats && def.caveats.length > 0 && (
              <section className="rounded-lg border-l-4 border-amber-400 bg-amber-50 py-2.5 pr-3 pl-3 text-sm text-amber-950 dark:border-amber-500 dark:bg-amber-950/40 dark:text-amber-100">
                <h3 className="flex items-center gap-1.5 font-semibold">
                  <IconAlert className="size-3.5" /> Ressalvas
                </h3>
                <ul className="mt-1.5 list-disc space-y-1 pl-5 leading-snug marker:text-amber-500">
                  {def.caveats.map((r) => (
                    <li key={r}>{r}</li>
                  ))}
                </ul>
              </section>
            )}
          </div>

          <footer className="flex items-center justify-between gap-3 border-t border-slate-200 bg-slate-50/80 px-6 py-3 text-sm dark:border-slate-700 dark:bg-slate-950/40">
            <span className="muted">Regras de todas as métricas</span>
            <Link to="/sobre#metodologia" className="link inline-flex items-center gap-1">
              Metodologia <IconArrow className="size-3.5" />
            </Link>
          </footer>
        </dialog>,
        document.body,
      )}
    </>
  );
}

interface MetricCardProps {
  label: string;
  value: ReactNode;
  detail?: ReactNode;
  comparisons?: { label: string; value: ReactNode }[];
  metric?: MetricKey;
  period?: string;
  warning?: string;
  className?: string;
  /** Short title above the comparisons (e.g. "Medianas"), so the labels fit in narrow cards. */
  comparisonsTitle?: string;
  /** Comparison chart (e.g. MetricComparison), between the value and the comparisons. */
  chart?: ReactNode;
}

/** Card with a large value, label, comparison and the "como é calculado" button. */
export function MetricCard({
  label,
  value,
  detail,
  comparisons = [],
  metric,
  period,
  warning,
  className = "",
  comparisonsTitle,
  chart,
}: MetricCardProps) {
  return (
    <div className={`card flex flex-col p-3 sm:p-6 ${className}`}>
      <div className="flex items-start justify-between gap-2">
        <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{label}</span>
        {metric && <HowWeCalculate metric={metric} period={period} />}
      </div>
      <div className="mt-1 text-2xl font-semibold tracking-tight tabular-nums">{value}</div>
      {detail && <div className="muted text-xs tabular-nums">{detail}</div>}
      {chart}
      {comparisons.length > 0 && (
        <dl className="mt-3 space-y-0.5 border-t border-slate-200 pt-3 text-xs dark:border-slate-700">
          {comparisonsTitle && <div className="label pb-1 text-[11px]">{comparisonsTitle}</div>}
          {comparisons.map((c) => (
            <div key={c.label} className="flex justify-between gap-2">
              <dt className="muted">{c.label}</dt>
              <dd className="font-medium tabular-nums">{c.value}</dd>
            </div>
          ))}
        </dl>
      )}
      {warning && <Caveat className="mt-2">{warning}</Caveat>}
    </div>
  );
}

interface IndicatorValueProps {
  indicator: Indicator;
  min?: number;
}

/**
 * "87,3%" with the base ("412 de 472") in the tooltip. With a small base, the value is dimmed and the base appears
 * beside it in a neutral badge ("n = 1"): a percentage over few occurrences changes a lot with a single one.
 */
export function IndicatorValue({ indicator, min = 20 }: IndicatorValueProps) {
  if (indicator.percentual == null) return <span className="muted">sem dados</span>;
  const small = indicator.total < min;

  return (
    <span
      className="inline-flex flex-wrap items-baseline gap-x-2 whitespace-nowrap"
      title={`${number(indicator.parte)} de ${number(indicator.total)}`}
    >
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

/**
 * "x de y" text of a percentage indicator; undefined when there is no percentage.
 *
 * @param indicator - Part, total and percentage.
 */
export function indicatorBase(indicator: Indicator) {
  return indicator.percentual == null ? undefined : `${number(indicator.parte)} de ${number(indicator.total)}`;
}

interface CaveatProps {
  children: ReactNode;
  className?: string;
}

/** Subtle notice about a limitation of the metric or the data. */
export function Caveat({ children, className = "" }: CaveatProps) {
  return (
    <p className={`flex items-start gap-1.5 text-xs text-amber-800 dark:text-amber-300 ${className}`}>
      <IconAlert className="mt-px size-3.5" />
      <span>{children}</span>
    </p>
  );
}

// ---------------------------------------------------------------- small elements

interface BadgeProps {
  children: ReactNode;
  tone?: "neutral" | "accent" | "warning";
}

/** Small tonal label (neutral, success, warning, danger). */
export function Badge({ children, tone = "neutral" }: BadgeProps) {
  const colors = {
    neutral: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
    accent: "bg-accent-50 text-accent-800 dark:bg-accent-950 dark:text-accent-200",
    warning: "bg-amber-50 text-amber-900 dark:bg-amber-950/50 dark:text-amber-200",
  };

  return (
    <span className={`inline-flex items-center rounded-md px-1.5 py-0.5 text-xs font-medium whitespace-nowrap ${colors[tone]}`}>{children}</span>
  );
}

interface ResultBadgeProps {
  result: VotingOutcome | null;
}

/** Voting outcome, without red/green. With no known outcome, no badge. */
export function ResultBadge({ result }: ResultBadgeProps) {
  if (result == null) return null;

  return <Badge tone={result === "APROVADA" ? "accent" : "neutral"}>{RESULT_LABEL[result]}</Badge>;
}

/** Copies a text; without clipboard access, shows the text to be copied by hand. */
export async function copyText(value: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(value);
    return true;
  } catch {
    window.prompt("Copie:", value);
    return false;
  }
}

/** Copies the page's address. */
export const copyAddress = () => copyText(window.location.href);

interface CopyTextProps {
  value?: string;
  text?: string;
  /** Accessible name when the visible text alone is ambiguous (several "Copiar" on one page); starts with it. */
  label?: string;
  copied?: string;
  className?: string;
}

/**
 * Announcer of the ActionsMenu around a CopyText: the menu closes right after the click, hiding the button's own
 * feedback, so the confirmation is read from a live region outside the menu.
 */
const MenuAnnouncer = createContext<((message: string) => void) | null>(null);

/** Copy button. Without `value`, copies the page's address. */
export function CopyText({
  value,
  text = "Copiar link desta pesquisa",
  label,
  copied: copiedText = "Link copiado",
  className = "btn",
}: CopyTextProps) {
  const [copied, setCopied] = useState(false);
  const announce = useContext(MenuAnnouncer);

  return (
    <button
      type="button"
      className={className}
      aria-label={label}
      onClick={async () => {
        if (await (value == null ? copyAddress() : copyText(value))) {
          announce?.(copiedText);
          setCopied(true);
          setTimeout(() => setCopied(false), 2000);
        }
      }}
    >
      <IconCopy />
      <span aria-live={announce ? undefined : "polite"}>{copied ? copiedText : text}</span>
    </button>
  );
}

interface CopyLinkProps {
  text?: string;
}

/** Button that copies the current page address. */
export const CopyLink = ({ text }: CopyLinkProps) => <CopyText text={text} />;

interface ActionsMenuProps {
  children: ReactNode;
  label?: string;
}

/**
 * "⋯" menu with a page's secondary actions. A <details>: opens without JavaScript; with it, closes on an outside
 * click, on Esc and after an item is chosen. Focus inside the menu when it closes goes back to its button.
 */
export function ActionsMenu({ children, label = "Mais ações" }: ActionsMenuProps) {
  const menu = useRef<HTMLDetailsElement>(null);
  const button = useRef<HTMLElement>(null);
  const [message, setMessage] = useState("");

  useEffect(() => {
    if (!message) return;
    const t = setTimeout(() => setMessage(""), 2500);
    return () => clearTimeout(t);
  }, [message]);

  useEffect(() => {
    const close = (e: Event) => {
      const m = menu.current;
      if (!m?.open) return;
      const target = e.target as Element;
      if (e instanceof KeyboardEvent ? e.key !== "Escape" : m.contains(target) && !target.closest("a, button")) return;
      const focusInside = m.contains(document.activeElement);
      m.open = false;
      if (focusInside) button.current?.focus();
    };
    document.addEventListener("click", close);
    document.addEventListener("keydown", close);
    return () => {
      document.removeEventListener("click", close);
      document.removeEventListener("keydown", close);
    };
  }, []);

  return (
    <>
      <details ref={menu} className="relative">
        <summary ref={button} className="btn list-none px-2 [&::-webkit-details-marker]:hidden" title={label}>
          <IconPlus />
          <span className="sr-only">{label}</span>
        </summary>
        <div className="absolute top-full right-0 z-30 mt-1 flex w-64 flex-col gap-0.5 rounded-xl border border-slate-200 bg-white p-1 shadow-xl dark:border-slate-700 dark:bg-slate-900">
          <MenuAnnouncer.Provider value={setMessage}>{children}</MenuAnnouncer.Provider>
        </div>
      </details>
      <span role="status" className="sr-only">
        {message}
      </span>
    </>
  );
}

interface TabsProps {
  vertical?: boolean;
  /** Name of the tab navigation, saying what the tabs are about (e.g. "Seções do deputado"). */
  label?: string;
  tabs: { href: string; title: string; active: boolean; icon?: ComponentType<SVGProps<SVGSVGElement>> }[];
}

/**
 * Tabs as links (each tab is its own URL, so they work without JavaScript and can be shared). Navigation between
 * sibling pages. vertical: a column list (side menu) instead of the underlined row.
 */
export function Tabs({ tabs, vertical = false, label = "Abas" }: TabsProps) {
  if (vertical) {
    return (
      <nav aria-label={label}>
        <ul className="card flex flex-col gap-0.5 p-1.5">
          {tabs.map((a) => (
            <li key={a.href}>
              <Link
                to={a.href}
                preventScrollReset
                aria-current={a.active ? "page" : undefined}
                className={`flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm font-medium ${
                  a.active
                    ? "bg-brand-50 text-brand-800 shadow-[inset_3px_0_0_var(--color-brand-600)] dark:bg-brand-900/40 dark:text-brand-200 dark:shadow-[inset_3px_0_0_var(--color-brand-400)]"
                    : "text-slate-600 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                }`}
              >
                {a.icon && <a.icon className={a.active ? "" : "opacity-80"} />}
                {a.title}
              </Link>
            </li>
          ))}
        </ul>
      </nav>
    );
  }

  return (
    <nav
      aria-label={label}
      className="-mx-3 overflow-x-auto px-3 [mask-image:linear-gradient(to_right,#000_calc(100%-2.5rem),transparent)] sm:mx-0 sm:px-0 sm:[mask-image:none]"
    >
      <ul className="flex gap-1 border-b border-slate-200 dark:border-slate-700">
        {tabs.map((a) => (
          <li key={a.href}>
            <Link
              to={a.href}
              preventScrollReset
              aria-current={a.active ? "page" : undefined}
              className={`-mb-px inline-flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm font-medium whitespace-nowrap ${
                a.active
                  ? "border-brand-600 text-brand-800 dark:border-brand-300 dark:text-brand-200"
                  : "border-transparent text-slate-600 hover:border-slate-300 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
              }`}
            >
              {a.icon && <a.icon className={a.active ? "" : "opacity-80"} />}
              {a.title}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}

interface SkeletonProps {
  className?: string;
}

/** Placeholder block shown while content loads. */
export function Skeleton({ className = "" }: SkeletonProps) {
  return (
    <div
      aria-hidden="true"
      className={`animate-[pulse-opacity_1.5s_ease-in-out_infinite] rounded-lg bg-slate-200 motion-reduce:animate-none dark:bg-slate-800 ${className}`}
    />
  );
}

interface CollapsibleTextProps {
  text: string;
  rows?: 2 | 3 | 4;
}

/** Long text that starts collapsed. */
export function CollapsibleText({ text, rows = 3 }: CollapsibleTextProps) {
  const [isOpen, setIsOpen] = useState(false);
  const clamp = { 2: "line-clamp-2", 3: "line-clamp-3", 4: "line-clamp-4" }[rows];
  // Long, or with more lines than the clamp shows (agenda descriptions come one item per line).
  const lengthy = text.length > 220 || text.split("\n").length > rows;

  return (
    <div>
      <p className={`text-sm whitespace-pre-line ${!isOpen && lengthy ? clamp : ""}`}>{text}</p>
      {lengthy && (
        <button type="button" aria-expanded={isOpen} className="link mt-1 text-sm" onClick={() => setIsOpen((a) => !a)}>
          {isOpen ? "Mostrar menos" : "Mostrar tudo"}
        </button>
      )}
    </div>
  );
}
