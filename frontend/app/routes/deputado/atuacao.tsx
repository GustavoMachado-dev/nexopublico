import { useState } from "react";
import { Link } from "react-router";
import type { Route } from "./+types/atuacao";
import { Empty } from "~/components/estados";
import { MetricCard, Section, Badge } from "~/components/ui";
import { fetchDeputyActivity } from "~/server/deputados.server";
import { withCache } from "~/lib/cache-cliente";
import { data, number } from "~/lib/formato";
import type { Activity } from "~/types/deputados";
import { routeId, integer } from "~/lib/url";
import { SOURCES } from "~/lib/citacao";
import { HowToCiteDeputy } from "~/components/deputado";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const term = integer(new URL(request.url).searchParams.get("legislatura"));
  return { atuacao: await fetchDeputyActivity(request, id, term) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/atuacao", args);

/** Leadership roles first; then full members and substitutes. */
const ROLE_WEIGHT = (role: string | null) =>
  !role ? 9 : /presidente/i.test(role) && !/vice/i.test(role) ? 0 : /vice/i.test(role) ? 1 : /relator|coordenador/i.test(role) ? 2 : /titular/i.test(role) ? 3 : 4;

export default function DeputyActivity({ loaderData }: Route.ComponentProps) {
  const { atuacao: a } = loaderData;
  const [showEnded, setShowEnded] = useState(false);
  const current = a.orgaos.filter((o) => o.atual).sort((x, y) => ROLE_WEIGHT(x.cargo) - ROLE_WEIGHT(y.cargo));
  const ended = a.orgaos.filter((o) => !o.atual);
  const fronts = [...a.frentes].sort((x, y) => ROLE_WEIGHT(x.cargo) - ROLE_WEIGHT(y.cargo) || x.frente.titulo.localeCompare(y.frente.titulo));

  return (
    <div className="space-y-6">
      <div className="grade-12">
        <MetricCard className="s3" rotulo="Comissões e órgãos atuais" valor={number(current.length)} detalhe={`${number(ended.length)} participações encerradas`} />
        <MetricCard className="s3" rotulo="Frentes parlamentares" valor={number(a.frentes.length)} detalhe={`${a.legislatura}ª legislatura`} />
        <MetricCard className="s6" rotulo="Relatorias" valor={number(a.relatorias)} detalhe="proposições em que foi designado relator" />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <Section titulo="Comissões e órgãos" descricao="Cargo e período de cada participação.">
          {a.orgaos.length === 0 ? (
            <Empty titulo="Sem participação registrada" sugestao={null} />
          ) : (
            <>
              <BodyList itens={current} />
              {ended.length > 0 && (
                <div className="mt-4 border-t border-slate-200 pt-3 dark:border-slate-700">
                  <button type="button" className="link text-sm" aria-expanded={showEnded} onClick={() => setShowEnded((m) => !m)}>
                    {showEnded ? "Esconder" : "Mostrar"} {number(ended.length)} participações encerradas
                  </button>
                  {showEnded && (
                    <div className="mt-3">
                      <BodyList itens={ended} />
                    </div>
                  )}
                </div>
              )}
            </>
          )}
        </Section>

        <Section titulo="Frentes parlamentares" descricao="Grupos temáticos de que o deputado é membro.">
          {fronts.length === 0 ? (
            <Empty titulo="Não participa de frentes nesta legislatura" sugestao={null} />
          ) : (
            <ul className="max-h-[32rem] space-y-1.5 overflow-y-auto pr-1 text-sm">
              {fronts.map((f) => (
                <li key={f.frente.id} className="flex items-start justify-between gap-3">
                  <Link to={`/frentes/${f.frente.id}`} className="link">
                    {f.frente.titulo}
                  </Link>
                  {f.cargo && !/membro/i.test(f.cargo) && <Badge tom="destaque">{f.cargo}</Badge>}
                </li>
              ))}
            </ul>
          )}
        </Section>
      </div>
      <HowToCiteDeputy assunto={`atuação na ${a.legislatura}ª legislatura`} recursos={[...SOURCES.orgaos, ...SOURCES.eventos, ...SOURCES.frentes, ...SOURCES.proposicoes]} efetivos={{ legislatura: a.legislatura }} />
    </div>
  );
}

function BodyList({ itens: items }: { itens: Activity["orgaos"] }) {
  return (
    <ul className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
      {items.map((o, i) => (
        <li key={`${o.orgao.id}-${o.cargo}-${i}`} className="flex items-start justify-between gap-3 py-2">
          <div className="min-w-0">
            <Link to={`/orgaos/${o.orgao.id}`} className="link">
              {o.orgao.sigla}
            </Link>
            <p className="suave line-clamp-2 text-xs">{o.orgao.nome}</p>
          </div>
          <div className="shrink-0 text-right">
            {o.cargo && <Badge tom={/presidente|relator|coordenador/i.test(o.cargo) ? "destaque" : "neutro"}>{o.cargo}</Badge>}
            <div className="suave mt-0.5 text-xs tabular-nums">
              {data(o.inicio)} – {o.fim ? data(o.fim) : "atual"}
            </div>
          </div>
        </li>
      ))}
    </ul>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
