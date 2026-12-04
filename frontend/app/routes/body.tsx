/**
 * Legislative body page: members, meetings in the year and stalled proposals.
 *
 * @module ~/routes/body
 * @layer presentation
 * @route /orgaos/:id
 */
import { Link } from "react-router";
import type { Route } from "./+types/body";
import { DeputyLink } from "~/components/deputy";
import { Table, type Column } from "~/components/table";
import { MetricCard, HowWeCalculate, Section, Badge, PageTitle } from "~/components/ui";
import { QuickFilter, yearOptions } from "~/components/filters";
import { fetchBody } from "~/server/bodies.server";
import { withCache } from "~/lib/client-cache";
import { data, number, percentage } from "~/lib/format";
import type { LegislativeBodyDetail } from "~/types/bodies";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/sharing";
import { previewDescription, bodyPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";
import { availableYears } from "~/server/references.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const year = new URL(request.url).searchParams.get("ano");
  const [body, years] = await Promise.all([fetchBody(request, id, year), availableYears("eventos")]);
  return { body: body, years: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("orgao", args);

type Member = LegislativeBodyDetail["membros"][number];

const WEIGHT = (role: string | null) =>
  !role ? 9 : /^presidente/i.test(role) ? 0 : /vice/i.test(role) ? 1 : /titular/i.test(role) ? 3 : /suplente/i.test(role) ? 4 : 2;

const columns: Column<Member>[] = [
  { title: "Deputado", principal: true, cell: (m) => <DeputyLink deputy={m.deputado} /> },
  {
    title: "Cargo",
    cell: (m) => (m.cargo ? <Badge tone={WEIGHT(m.cargo) <= 2 ? "accent" : "neutral"}>{m.cargo}</Badge> : "—"),
  },
  { title: "Desde", cell: (m) => <span className="tabular-nums">{data(m.desde)}</span> },
];

export default function LegislativeBodyPage({ loaderData }: Route.ComponentProps) {
  const { body: o, years: years } = loaderData;
  const preview = bodyPreview(o);
  const members = [...o.membros].sort((a, b) => WEIGHT(a.cargo) - WEIGHT(b.cargo) || (a.deputado.nome ?? "").localeCompare(b.deputado.nome ?? ""));

  return (
    <>
      <PageMeta
        title={`${o.sigla} — ${o.apelido ?? o.nome}`}
        description={previewDescription(preview)}
        image={previewImage("orgaos", o.id, preview, { ano: o.ano })}
      />
      <PageTitle
        overline={[o.tipo, o.situacao].filter(Boolean).join(" · ")}
        title={o.sigla}
        description={o.nome}
        goBack={{ href: "/orgaos", text: "Comissões e órgãos" }}
        actions={<QuickFilter name="ano" label="Ano" value={String(o.ano)} options={yearOptions(years)} columns={4} />}
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <MetricCard label="Membros atuais" value={number(o.membros.length)} detail={o.sala ?? undefined} />
          <MetricCard
            label={`Reuniões em ${o.ano}`}
            value={number(o.reunioesRealizadas)}
            detail={`realizadas · ${number(o.reunioesCanceladas)} canceladas`}
          />
          <MetricCard label="Presença média" value={percentage(o.presencaMedia)} detail={`nas reuniões de ${o.ano}`} metric="presencaReunioes" />
          <MetricCard label="Proposições aguardando" value={number(o.proposicoesAguardando)} detail="com a última movimentação para este órgão" />
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <Section title="Membros" description="Presidência primeiro; depois titulares e suplentes.">
            <div className="max-h-[36rem] overflow-y-auto">
              <Table items={members} columns={columns} rowKey={(m, i) => `${m.deputado.id}-${i}`} caption="Membros" />
            </div>
          </Section>

          <Section
            title="Paradas há mais tempo"
            description={
              <span className="inline-flex items-center gap-1">
                Proposições cuja última movimentação foi para este órgão. <HowWeCalculate metric="tramitacao" />
              </span>
            }
          >
            {o.maisTempoParadas.length === 0 ? (
              <p className="muted text-sm">Nenhuma proposição aguardando.</p>
            ) : (
              <ol className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
                {o.maisTempoParadas.map((p) => (
                  <li key={p.proposicao.id} className="flex items-start justify-between gap-3 py-2">
                    <div className="min-w-0">
                      <Link to={`/proposicoes/${p.proposicao.id}`} className="link">
                        {p.proposicao.titulo}
                      </Link>
                      {p.proposicao.ementa && <p className="muted line-clamp-2 text-xs">{p.proposicao.ementa}</p>}
                    </div>
                    <div className="shrink-0 text-right">
                      <div className="font-semibold tabular-nums">{number(p.dias)} dias</div>
                      <div className="muted text-xs tabular-nums">desde {data(p.desde)}</div>
                    </div>
                  </li>
                ))}
              </ol>
            )}
            <Link to={`/proposicoes?orgao=${o.id}&ordenarPor=ultimaTramitacao`} className="link mt-3 inline-block text-sm">
              Ver todas as proposições neste órgão
            </Link>
          </Section>
        </div>
      </div>
      <HowToCite
        title={`${o.sigla} — ${o.apelido ?? o.nome} em ${o.ano}`}
        resources={[...SOURCES.orgaos, ...SOURCES.eventos]}
        years={[o.ano]}
        effective={{ ano: o.ano }}
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
