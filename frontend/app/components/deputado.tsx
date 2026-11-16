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

/** Foto oficial da Câmara; sem foto (ou se ela falhar), as iniciais. */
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

/** Foto da Câmara a partir do id (para listas que só trazem a referência do deputado). */
export const deputyPhoto = (id: number) => `https://www.camara.leg.br/internet/deputado/bandep/${id}.jpg`;

/** "Nome (PT-SP)" com link para o perfil. */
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

/** Cartão da listagem de deputados (visão em grade), com as métricas principais. */
/** Sem lançamentos e sem votações no período: nenhum número a mostrar (o zero seria uma medida que não existe). */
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
        // Uma linha por métrica (rótulo à esquerda, valor à direita): os valores nunca disputam a largura do cartão.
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
 * "Como citar" das abas do deputado: o título leva o nome, a legislatura vem do perfil (layout) e os arquivos
 * anuais são os anos da legislatura, a não ser que a aba informe outros.
 *
 * @param assunto  O que a aba mostra ("gastos da cota parlamentar em 2025").
 * @param anos     Anos dos arquivos; null para todos os anos carregados.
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
