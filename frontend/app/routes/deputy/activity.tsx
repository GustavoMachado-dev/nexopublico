/**
 * Deputy activity tab: legislative bodies, meeting attendance and parliamentary fronts.
 *
 * @module ~/routes/deputy/activity
 * @layer presentation
 * @route /deputados/:id/atuacao
 */
import { useState } from "react";
import { Link } from "react-router";
import type { Route } from "./+types/activity";
import { Empty } from "~/components/states";
import { MetricCard, Section, Badge } from "~/components/ui";
import { fetchDeputyActivity } from "~/server/deputies.server";
import { withCache } from "~/lib/client-cache";
import { data, number } from "~/lib/format";
import type { Activity } from "~/types/deputies";
import { routeId, integer } from "~/lib/url";
import { SOURCES } from "~/lib/citation";
import { DeputyMeta, HowToCiteDeputy } from "~/components/deputy";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const term = integer(new URL(request.url).searchParams.get("legislatura"));
  return { activity: await fetchDeputyActivity(request, id, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/atuacao", args);

/** Leadership roles first; then full members and substitutes. */
const ROLE_WEIGHT = (role: string | null) =>
  !role
    ? 9
    : /presidente/i.test(role) && !/vice/i.test(role)
      ? 0
      : /vice/i.test(role)
        ? 1
        : /relator|coordenador/i.test(role)
          ? 2
          : /titular/i.test(role)
            ? 3
            : 4;

export default function DeputyActivity({ loaderData }: Route.ComponentProps) {
  const { activity: a } = loaderData;
  const [showEnded, setShowEnded] = useState(false);
  const current = a.orgaos.filter((o) => o.atual).sort((x, y) => ROLE_WEIGHT(x.cargo) - ROLE_WEIGHT(y.cargo));
  const ended = a.orgaos.filter((o) => !o.atual);
  const fronts = [...a.frentes].sort((x, y) => ROLE_WEIGHT(x.cargo) - ROLE_WEIGHT(y.cargo) || x.frente.titulo.localeCompare(y.frente.titulo));

  return (
    <div className="space-y-6">
      <DeputyMeta tab="Atuação" />
      <div className="grid-12">
        <MetricCard
          className="s3"
          label="Comissões e órgãos atuais"
          value={number(current.length)}
          detail={`${number(ended.length)} participações encerradas`}
        />
        <MetricCard className="s3" label="Frentes parlamentares" value={number(a.frentes.length)} detail={`${a.legislatura}ª legislatura`} />
        <MetricCard className="s6" label="Relatorias" value={number(a.relatorias)} detail="proposições em que foi designado relator" />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <Section title="Comissões e órgãos" description="Cargo e período de cada participação.">
          {a.orgaos.length === 0 ? (
            <Empty title="Sem participação registrada" suggestion={null} />
          ) : (
            <>
              <BodyList items={current} />
              {ended.length > 0 && (
                <div className="mt-4 border-t border-slate-200 pt-3 dark:border-slate-700">
                  <button type="button" className="link text-sm" aria-expanded={showEnded} onClick={() => setShowEnded((m) => !m)}>
                    {showEnded ? "Esconder" : "Mostrar"} {number(ended.length)} participações encerradas
                  </button>
                  {showEnded && (
                    <div className="mt-3">
                      <BodyList items={ended} />
                    </div>
                  )}
                </div>
              )}
            </>
          )}
        </Section>

        <Section title="Frentes parlamentares" description="Grupos temáticos dos quais faz parte.">
          {fronts.length === 0 ? (
            <Empty title="Não participa de frentes nesta legislatura" suggestion={null} />
          ) : (
            <ul className="max-h-[32rem] space-y-1.5 overflow-y-auto pr-1 text-sm">
              {fronts.map((f) => (
                <li key={f.frente.id} className="flex items-start justify-between gap-3">
                  <Link to={`/frentes/${f.frente.id}`} className="link">
                    {f.frente.titulo}
                  </Link>
                  {f.cargo && !/membro/i.test(f.cargo) && <Badge tone="accent">{f.cargo}</Badge>}
                </li>
              ))}
            </ul>
          )}
        </Section>
      </div>
      <HowToCiteDeputy
        subject={`atuação na ${a.legislatura}ª legislatura`}
        resources={[...SOURCES.orgaos, ...SOURCES.eventos, ...SOURCES.frentes, ...SOURCES.proposicoes]}
        effective={{ legislatura: a.legislatura }}
      />
    </div>
  );
}

interface BodyListProps {
  items: Activity["orgaos"];
}

function BodyList({ items }: BodyListProps) {
  return (
    <ul className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
      {items.map((o, i) => (
        <li key={`${o.orgao.id}-${o.cargo}-${i}`} className="flex items-start justify-between gap-3 py-2">
          <div className="min-w-0">
            <Link to={`/orgaos/${o.orgao.id}`} className="link">
              {o.orgao.sigla}
            </Link>
            <p className="muted line-clamp-2 text-xs">{o.orgao.nome}</p>
          </div>
          <div className="shrink-0 text-right">
            {o.cargo && <Badge tone={/presidente|relator|coordenador/i.test(o.cargo) ? "accent" : "neutral"}>{o.cargo}</Badge>}
            <div className="muted mt-0.5 text-xs tabular-nums">
              {data(o.inicio)} – {o.fim ? data(o.fim) : "atual"}
            </div>
          </div>
        </li>
      ))}
    </ul>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
