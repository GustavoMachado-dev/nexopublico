/**
 * Deputy building blocks: photo with initials fallback, link, card, out-of-office notice and the deputy pages'
 * metadata and citation block.
 *
 * @module ~/components/deputy
 * @layer presentation
 */
import { useState } from "react";
import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputyLoader } from "~/routes/deputy/layout";
import { termYears, SOURCES } from "~/lib/citation";
import { compactCurrency, deputyName, partyState } from "~/lib/format";
import type { Effective } from "~/lib/permalink";
import { deputyPreview, previewDescription } from "~/lib/sharing";
import { useReferences } from "~/lib/use-references";
import type { DeputyRef } from "~/types/common";
import type { DeputyListing } from "~/types/deputies";
import { HowToCite } from "./citation";
import { SpendingByMonth } from "./comparison";
import { IconClock } from "./icons";
import { PageMeta, previewImage } from "./sharing";
import { Badge, IndicatorValue } from "./ui";

const SIZES = {
  p: "size-8 text-xs",
  m: "size-12 text-sm",
  g: "size-24 text-2xl",
  /** Large from sm up and medium-large on a phone, beside the name in the profile header. */
  r: "size-16 text-lg sm:size-24 sm:text-2xl",
} as const;

interface AvatarProps {
  name: string;
  photoUrl?: string | null;
  size?: keyof typeof SIZES;
}

/** Official Chamber photo; without a photo (or if it fails to load), the initials. */
export function Avatar({ name, photoUrl, size = "m" }: AvatarProps) {
  const [failed, setFailed] = useState(false);
  const initials = name
    .split(/\s+/)
    .filter((p) => p.length > 2 || /^[A-ZÁÉÍÓÚ]/.test(p))
    .slice(0, 2)
    .map((p) => p[0])
    .join("")
    .toUpperCase();
  const cls = `${SIZES[size]} shrink-0 rounded-full`;

  if (!photoUrl || failed) {
    return (
      <span
        aria-hidden="true"
        className={`${cls} inline-flex items-center justify-center bg-slate-200 font-semibold text-slate-600 dark:bg-slate-700 dark:text-slate-300`}
      >
        {initials}
      </span>
    );
  }

  return (
    <img
      src={photoUrl}
      alt=""
      loading="lazy"
      decoding="async"
      onError={() => setFailed(true)}
      className={`${cls} bg-slate-200 object-cover object-top dark:bg-slate-700`}
    />
  );
}

interface DeputyLinkProps {
  deputy: DeputyRef;
  showParty?: boolean;
}

/** "Nome (PT-SP)" linking to the profile. */
export function DeputyLink({ deputy, showParty = true }: DeputyLinkProps) {
  const acronym = partyState(deputy);

  return (
    <span>
      <Link to={`/deputados/${deputy.id}`} className="link">
        {deputyName(deputy)}
      </Link>
      {showParty && acronym && <span className="muted ml-1 text-xs whitespace-nowrap">{acronym}</span>}
    </span>
  );
}

/** Mandate situations in office: the holder ("Exercício") and the substitute called in their place ("Convocado"). */
export const IN_OFFICE: ReadonlySet<string> = new Set(["Exercício", "Convocado"]);

/** No expense entries and no voting events in the period: no number to show (zero would be a nonexistent measure). */
export function outOfOffice(d: DeputyListing) {
  return d.metricas.lancamentos === 0 && d.metricas.presencaVotacoes.percentual == null;
}

interface DeputyCardProps {
  d: DeputyListing;
}

/** Card metric: label over value on a phone, label and value on the same row from sm up. */
const METRIC_ROW = "flex min-w-0 flex-col sm:flex-row sm:items-baseline sm:justify-between sm:gap-3";

/** Card metric label: smaller on a phone, where the three labels share one row. */
const METRIC_LABEL = "muted text-xs sm:text-sm";

/** Deputy listing card (grid view), with the main metrics (no monthly chart on a phone). */
export function DeputyCard({ d }: DeputyCardProps) {
  const m = d.metricas;

  return (
    <Link to={`/deputados/${d.id}`} className="card flex h-full flex-col p-3 transition hover:border-accent-300 sm:p-6 dark:hover:border-accent-700">
      <div className="flex items-center gap-3">
        <Avatar name={d.nome} photoUrl={d.urlFoto} />
        <div className="min-w-0">
          <div className="truncate font-semibold">{d.nome}</div>
          <div className="muted text-sm">
            {[d.partido, d.uf].filter(Boolean).join(" · ")}
            {d.situacao && d.situacao !== "Exercício" && (
              <span className="ml-1.5">
                <Badge>{d.situacao}</Badge>
              </span>
            )}
          </div>
        </div>
      </div>
      {outOfOffice(d) ? (
        <p className="muted mt-3 flex items-center gap-1.5 border-t border-slate-200 pt-3 text-sm sm:mt-6 dark:border-slate-700">
          <IconClock className="size-3.5" /> Fora de exercício no período
        </p>
      ) : (
        // Phone: the three metrics side by side (label over value); from sm up, one row per metric (label on the left,
        // value on the right), so values never compete for the card's width.
        <dl className="mt-3 grid grid-cols-3 gap-2 border-t border-slate-200 pt-2 text-sm sm:mt-6 sm:flex sm:flex-col sm:gap-1.5 sm:pt-3 dark:border-slate-700">
          <div className={METRIC_ROW}>
            <dt className={METRIC_LABEL}>Gasto</dt>
            <dd className="font-semibold whitespace-nowrap tabular-nums">{compactCurrency(m.gasto)}</dd>
          </div>
          <div className={METRIC_ROW}>
            <dt className={METRIC_LABEL}>Presença</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicator={m.presencaVotacoes} />
            </dd>
          </div>
          <div className={METRIC_ROW}>
            <dt className={METRIC_LABEL}>Fidelidade</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicator={m.fidelidadePartidaria} />
            </dd>
          </div>
        </dl>
      )}
      {/* The monthly mini-chart only from sm up: on a phone it would double the card's height. */}
      {/* Hidden from screen readers: its month-by-month description would become part of the link's name. The
          deputy's page has the same series in the Gastos tab. */}
      {d.gastoMensal && !outOfOffice(d) && (
        <div className="mt-6 hidden sm:block" aria-hidden="true">
          <SpendingByMonth values={d.gastoMensal.valores} year={d.gastoMensal.ano} format={compactCurrency} />
        </div>
      )}
    </Link>
  );
}

/**
 * Title of a deputy page: "Nome (PT-SP)" on the profile (Gastos tab), with the tab in front on the others, so that
 * each tab has its own title: "Votações — Nome (PT-SP)".
 */
export function deputyPageTitle(name: string, acronyms: string, tab?: string) {
  const deputy = acronyms ? `${name} (${acronyms})` : name;
  return tab ? `${tab} — ${deputy}` : deputy;
}

interface DeputyMetaProps {
  /** Tab name; none on the profile's main tab. */
  tab?: string;
}

/** Metadata of a deputy tab (title, description, preview image, feed), from the profile the layout loaded. */
export function DeputyMeta({ tab }: DeputyMetaProps) {
  const profile = useRouteLoaderData<typeof deputyLoader>("routes/deputy/layout")?.profile;
  if (!profile) return null;
  const preview = deputyPreview(profile);
  const mandate = profile.mandatoAtual;

  return (
    <PageMeta
      title={deputyPageTitle(profile.nome, partyState({ partido: mandate?.partido ?? null, uf: mandate?.uf ?? null }), tab)}
      description={previewDescription(preview)}
      image={previewImage("deputados", profile.id, preview, { legislatura: profile.legislatura })}
      feed={{ path: `/feeds/deputados/${profile.id}.xml`, title: `${profile.nome}: votos e proposições` }}
    />
  );
}

interface HowToCiteDeputyProps {
  subject: string;
  resources: readonly string[];
  years?: readonly number[] | null;
  effective?: Effective;
}

/**
 * "Como citar" (how to cite) for the deputy tabs: the title carries the name, the legislative term comes from the
 * profile (layout) and the annual files are the legislative term's years, unless the tab specifies others.
 *
 * @param subject - What the tab shows ("gastos da cota parlamentar em 2025").
 * @param years - Years of the files; null for all loaded years.
 */
export function HowToCiteDeputy({ subject, resources, years, effective }: HowToCiteDeputyProps) {
  const profile = useRouteLoaderData<typeof deputyLoader>("routes/deputy/layout")?.profile;
  const { legislaturas: terms } = useReferences();
  if (!profile) return null;

  return (
    <HowToCite
      title={`${profile.nome}: ${subject}`}
      resources={[...SOURCES.deputados, ...resources]}
      years={years === null ? undefined : (years ?? termYears(terms, profile.legislatura))}
      effective={{ legislatura: profile.legislatura, ...effective }}
    />
  );
}
