/**
 * Chamber agenda: events of the legislative bodies by week or month, with filters by body and kind.
 *
 * @module ~/routes/agenda
 * @layer presentation
 * @route /agenda
 */
import { Link } from "react-router";
import type { Route } from "./+types/agenda";
import { Empty } from "~/components/states";
import { FilterBar, SelectField, type FilterDefinition } from "~/components/filters";
import { IconDocument, IconExternal } from "~/components/icons";
import { Pagination } from "~/components/table";
import { Caveat, Section, Badge, CollapsibleText, PageTitle } from "~/components/ui";
import { listEvents } from "~/server/bodies.server";
import { withCache } from "~/lib/client-cache";
import { dayOfWeek, todayInBrasilia, weekStart, addDays, valid } from "~/lib/dates";
import { data, firstUpper, htmlToText } from "~/lib/format";
import type { LegislativeEvent } from "~/types/bodies";
import { useLinkWithParameters } from "~/lib/use-parameters";
import { useReferences } from "~/lib/use-references";
import { externalLink } from "~/lib/url";
import { PageMeta } from "~/components/sharing";
import { dataStatus } from "~/server/references.server";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const today = todayInBrasilia();
  const requested = search.get("semana");
  // No week chosen: the current one or, if the database has no events from today on, the week of the last event.
  const lastEvent = (await dataStatus().catch(() => null))?.datas.ultimoEvento ?? null;
  const reference = lastEvent && lastEvent < today ? lastEvent : today;
  const start = weekStart(valid(requested) ? requested : reference);
  const end = addDays(start, 6);
  const events = await listEvents(request, {
    dataInicio: start,
    dataFim: end,
    orgao: search.get("orgao"),
    tipo: search.get("tipo"),
    pagina: search.get("pagina"),
    itens: 50,
  });
  return { events, start, end, today, lastEventWeek: !valid(requested) && reference !== today ? lastEvent : null };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("agenda", args);

export default function Agenda({ loaderData }: Route.ComponentProps) {
  const { events, start, end, today, lastEventWeek } = loaderData;
  const refs = useReferences();
  const linkWith = useLinkWithParameters();
  const currentWeek = weekStart(today);

  const byDay = new Map<string, LegislativeEvent[]>();
  for (const e of events.itens) {
    const day = e.inicio?.slice(0, 10) ?? "sem data";
    byDay.set(day, [...(byDay.get(day) ?? []), e]);
  }

  const bodyOptions = [
    { value: "PLEN", text: "PLEN — Plenário" },
    ...refs.comissoes.map((c) => ({ value: c.sigla ?? c.id, text: `${c.sigla} — ${c.nome}` })),
  ];
  const kindOptions = refs.tiposEvento.map((t) => ({ value: t.nome, text: t.nome }));
  const filters: FilterDefinition[] = [
    { param: "orgao", label: "Órgão" },
    { param: "tipo", label: "Tipo" },
  ];

  return (
    <>
      <PageMeta title="Agenda da Câmara" />
      <PageTitle
        title="Agenda"
        description="Sessões, reuniões de comissão e audiências públicas, semana a semana."
        actions={
          <Link to="/orgaos" className="btn">
            Comissões e órgãos
          </Link>
        }
      />

      {lastEventWeek && (
        <Caveat className="mb-4">
          A base não tem eventos de hoje em diante. Mostrando a semana do último evento carregado ({data(lastEventWeek)}); use as setas para navegar.
        </Caveat>
      )}
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Link to={linkWith({ semana: addDays(start, -7) })} className="btn" preventScrollReset>
          ← Semana anterior
        </Link>
        <span className="px-2 font-medium tabular-nums">
          {data(start)} a {data(end)}
        </span>
        <Link to={linkWith({ semana: addDays(start, 7) })} className="btn" preventScrollReset>
          Próxima semana →
        </Link>
        {start !== currentWeek && (
          <Link to={linkWith({ semana: null })} className="link text-sm" preventScrollReset>
            Voltar para esta semana
          </Link>
        )}
      </div>

      <FilterBar filters={filters} keep={["semana"]}>
        <SelectField name="orgao" label="Órgão" options={bodyOptions} className="sm:col-span-2" />
        <SelectField name="tipo" label="Tipo de evento" options={kindOptions} className="sm:col-span-2" />
      </FilterBar>

      {events.itens.length === 0 ? (
        <Section>
          <Empty
            title="Nenhum evento nesta semana"
            suggestion="A Câmara publica a agenda com poucos dias de antecedência, e o recesso não tem sessões. Veja a semana anterior."
          />
        </Section>
      ) : (
        <div className="space-y-6">
          {[...byDay.entries()].map(([day, items]) => (
            <section key={day} aria-labelledby={`dia-${day}`}>
              <h2 id={`dia-${day}`} className="mb-2 flex items-baseline gap-2 font-semibold">
                <span>{firstUpper(day === "sem data" ? day : dayOfWeek(day))}</span>
                <span className="muted text-sm font-normal tabular-nums">{day !== "sem data" && data(day)}</span>
                {day === today && <Badge tone="accent">hoje</Badge>}
              </h2>
              <ul className="space-y-2">
                {items.map((e) => {
                  const description = e.descricao ? htmlToText(e.descricao) : "";

                  return (
                    <li key={e.id} className="card grid gap-3 p-4 sm:grid-cols-[6rem_1fr]">
                      <div className="text-sm font-semibold tabular-nums">
                        {e.inicio?.slice(11, 16) ?? "—"}
                        {e.fim && <span className="muted font-normal"> – {e.fim.slice(11, 16)}</span>}
                      </div>
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2 text-sm">
                          <span className="font-medium">{e.tipo ?? "Evento"}</span>
                          {e.orgaos.map((o) => (
                            <Badge key={o} tone="accent">
                              {o}
                            </Badge>
                          ))}
                          {e.situacao && <Badge tone={/cancelad/i.test(e.situacao) ? "warning" : "neutral"}>{e.situacao}</Badge>}
                        </div>
                        {description && (
                          <div className="mt-1.5">
                            <CollapsibleText text={description} rows={2} />
                          </div>
                        )}
                        <div className="muted mt-1.5 flex flex-wrap gap-x-4 gap-y-1 text-xs">
                          {e.local && <span>{e.local}</span>}
                          {externalLink(e.urlPauta) && (
                            <a href={externalLink(e.urlPauta)} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
                              <IconDocument className="size-3.5" /> Pauta <IconExternal className="size-3" />
                            </a>
                          )}
                        </div>
                      </div>
                    </li>
                  );
                })}
              </ul>
            </section>
          ))}
          <Pagination page={events} />
        </div>
      )}
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
