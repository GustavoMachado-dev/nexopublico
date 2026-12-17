/**
 * Deputy building blocks: photo with initials fallback, link, card, out-of-office notice and the deputy pages'
 * citation block.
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
import { useReferences } from "~/lib/use-references";
import type { DeputyRef } from "~/types/common";
import type { DeputyListing } from "~/types/deputies";
import { HowToCite } from "./citation";
import { SpendingByMonth } from "./comparison";
import { IconClock } from "./icons";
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

/** Chamber photo from the id (for lists that only carry the deputy reference). */
export const deputyPhoto = (id: number) => `https://www.camara.leg.br/internet/deputado/bandep/${id}.jpg`;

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

/** No expense entries and no voting events in the period: no number to show (zero would be a nonexistent measure). */
export function outOfOffice(d: DeputyListing) {
  return d.metricas.lancamentos === 0 && d.metricas.presencaVotacoes.percentual == null;
}

interface DeputyCardProps {
  d: DeputyListing;
}

/** Deputy listing card (grid view), with the main metrics. */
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
        <p className="muted mt-6 flex items-center gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <IconClock className="size-3.5" /> Fora de exercício no período
        </p>
      ) : (
        // One row per metric (label on the left, value on the right): values never compete for the card's width.
        <dl className="mt-6 flex flex-col gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <div className="flex items-baseline justify-between gap-3">
            <dt className="muted">Gasto</dt>
            <dd className="font-semibold whitespace-nowrap tabular-nums">{compactCurrency(m.gasto)}</dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="muted">Presença</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicator={m.presencaVotacoes} />
            </dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="muted">Fidelidade</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicator={m.fidelidadePartidaria} />
            </dd>
          </div>
        </dl>
      )}
      {d.gastoMensal && !outOfOffice(d) && (
        <div className="mt-6">
          <SpendingByMonth values={d.gastoMensal.valores} year={d.gastoMensal.ano} format={compactCurrency} />
        </div>
      )}
    </Link>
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
