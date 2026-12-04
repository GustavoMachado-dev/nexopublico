/**
 * Parliamentary front page: members and composition by party.
 *
 * @module ~/routes/front
 * @layer presentation
 * @route /frentes/:id
 */
import type { Route } from "./+types/front";
import { DeputyLink } from "~/components/deputy";
import { HorizontalBars } from "~/components/charts";
import { IconDocument, IconExternal } from "~/components/icons";
import { MetricCard, Section, Badge, CollapsibleText, PageTitle } from "~/components/ui";
import { fetchFront } from "~/server/fronts.server";
import { withCache } from "~/lib/client-cache";
import { data, deputyName, number, partyState } from "~/lib/format";
import { routeId, externalLink } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/sharing";
import { previewDescription, frontPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  return { front: await fetchFront(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frente", args);

export default function ParliamentaryFrontPage({ loaderData }: Route.ComponentProps) {
  const { front: f } = loaderData;
  const preview = frontPreview(f);
  const members = [...f.membros].sort(
    (a, b) =>
      Number(/membro/i.test(a.cargo ?? "membro")) - Number(/membro/i.test(b.cargo ?? "membro")) ||
      deputyName(a.deputado).localeCompare(deputyName(b.deputado)),
  );

  return (
    <>
      <PageMeta title={f.titulo} description={previewDescription(preview)} image={previewImage("frentes", f.id, preview)} />
      <PageTitle
        overline={`Frente parlamentar · ${f.legislatura}ª legislatura`}
        title={f.titulo}
        goBack={{ href: "/frentes", text: "Frentes parlamentares" }}
        actions={
          externalLink(f.urlDocumento) ? (
            <a href={externalLink(f.urlDocumento)} target="_blank" rel="noreferrer" className="btn">
              <IconDocument /> Documento de criação <IconExternal className="size-3" />
            </a>
          ) : undefined
        }
      />

      <div className="space-y-6">
        <div className="grid-12">
          <MetricCard className="s3" label="Deputados membros" value={number(f.membros.length)} />
          <MetricCard
            className="s3"
            label="Coordenação"
            value={<span className="text-lg">{f.coordenador ? deputyName(f.coordenador) : "—"}</span>}
            detail={f.coordenador ? partyState(f.coordenador) : undefined}
          />
          <MetricCard
            className="s6"
            label="Criação"
            value={<span className="text-lg">{data(f.criacao)}</span>}
            detail={f.telefone ? `Telefone ${f.telefone}` : undefined}
          />
        </div>

        <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
          <Section title="Membros por partido" description="Partido atual de cada deputado.">
            <HorizontalBars
              color="bg-slate-500/70 dark:bg-slate-400/60"
              bars={f.porPartido.map((p) => ({ key: p.partido, label: p.partido, value: p.membros, text: number(p.membros) }))}
            />
          </Section>

          <Section title="Membros">
            <ul className="grid max-h-[40rem] gap-x-6 gap-y-1.5 overflow-y-auto text-sm sm:grid-cols-2">
              {members.map((m) => (
                <li key={m.deputado.id} className="flex items-center justify-between gap-2">
                  <DeputyLink deputy={m.deputado} />
                  {m.cargo && !/membro/i.test(m.cargo) && <Badge tone="accent">{m.cargo}</Badge>}
                </li>
              ))}
            </ul>
          </Section>
        </div>

        {f.situacao && (
          <Section title="Histórico do registro" description="Como publicado pela Câmara.">
            <CollapsibleText text={f.situacao} rows={3} />
          </Section>
        )}
      </div>
      <HowToCite title={f.titulo} resources={SOURCES.frentes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
