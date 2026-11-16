import { useState } from "react";
import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputadoLoader } from "~/routes/deputado/layout";
import { termYears, SOURCES } from "~/lib/citacao";
import { compactCurrency, deputyName, partyState } from "~/lib/formato";
import type { Effective } from "~/lib/link-permanente";
import { useReferences } from "~/lib/use-referencias";
import type { DeputyRef } from "~/types/comum";
import type { DeputyListing } from "~/types/deputados";
import { HowToCite } from "./citacao";
import { SpendingByMonth } from "./comparacao";
import { IconClock } from "./icones";
import { Badge, IndicatorValue } from "./ui";

const SIZES = {
  p: "size-8 text-xs",
  m: "size-12 text-sm",
  g: "size-24 text-2xl",
} as const;

/** Official Chamber photo; without a photo (or if it fails to load), the initials. */
export function Avatar({
  nome: name,
  urlFoto: photoUrl,
  tamanho: size = "m",
}: {
  nome: string;
  urlFoto?: string | null;
  tamanho?: keyof typeof SIZES;
}) {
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

/** "Nome (PT-SP)" linking to the profile. */
export function DeputyLink({ deputado: deputy, mostrarPartido: showParty = true }: { deputado: DeputyRef; mostrarPartido?: boolean }) {
  const acronym = partyState(deputy);
  return (
    <span>
      <Link to={`/deputados/${deputy.id}`} className="link">
        {deputyName(deputy)}
      </Link>
      {showParty && acronym && <span className="suave ml-1 text-xs whitespace-nowrap">{acronym}</span>}
    </span>
  );
}

/** Deputy listing card (grid view), with the main metrics. */
/** No expense entries and no voting events in the period: no number to show (zero would be a nonexistent measure). */
export function outOfOffice(d: DeputyListing) {
  return d.metricas.lancamentos === 0 && d.metricas.presencaVotacoes.percentual == null;
}

export function DeputyCard({ d }: { d: DeputyListing }) {
  const m = d.metricas;
  return (
    <Link to={`/deputados/${d.id}`} className="cartao flex h-full flex-col p-3 transition hover:border-destaque-300 sm:p-6 dark:hover:border-destaque-700">
      <div className="flex items-center gap-3">
        <Avatar nome={d.nome} urlFoto={d.urlFoto} />
        <div className="min-w-0">
          <div className="truncate font-semibold">{d.nome}</div>
          <div className="suave text-sm">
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
        <p className="suave mt-6 flex items-center gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <IconClock className="size-3.5" /> Fora de exercício no período
        </p>
      ) : (
        // One row per metric (label on the left, value on the right): values never compete for the card's width.
        <dl className="mt-6 flex flex-col gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Gasto</dt>
            <dd className="font-semibold whitespace-nowrap tabular-nums">{compactCurrency(m.gasto)}</dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Presença</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicador={m.presencaVotacoes} />
            </dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Fidelidade</dt>
            <dd className="font-semibold tabular-nums">
              <IndicatorValue indicador={m.fidelidadePartidaria} />
            </dd>
          </div>
        </dl>
      )}
      {d.gastoMensal && !outOfOffice(d) && (
        <div className="mt-6">
          <SpendingByMonth valores={d.gastoMensal.valores} ano={d.gastoMensal.ano} formatar={compactCurrency} />
        </div>
      )}
    </Link>
  );
}

/**
 * "Como citar" (how to cite) for the deputy tabs: the title carries the name, the legislative term comes from the
 * profile (layout) and the annual files are the legislative term's years, unless the tab specifies others.
 *
 * @param assunto  What the tab shows ("gastos da cota parlamentar em 2025").
 * @param anos     Years of the files; null for all loaded years.
 */
export function HowToCiteDeputy({
  assunto: subject,
  recursos: resources,
  anos: years,
  efetivos: effective,
}: {
  assunto: string;
  recursos: readonly string[];
  anos?: readonly number[] | null;
  efetivos?: Effective;
}) {
  const profile = useRouteLoaderData<typeof deputadoLoader>("routes/deputado/layout")?.perfil;
  const { legislaturas: terms } = useReferences();
  if (!profile) return null;
  return (
    <HowToCite
      titulo={`${profile.nome}: ${subject}`}
      recursos={[...SOURCES.deputados, ...resources]}
      anos={years === null ? undefined : (years ?? termYears(terms, profile.legislatura))}
      efetivos={{ legislatura: profile.legislatura, ...effective }}
    />
  );
}
