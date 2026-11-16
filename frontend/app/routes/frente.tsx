import type { Route } from "./+types/frente";
import { DeputyLink } from "~/components/deputado";
import { HorizontalBars } from "~/components/graficos";
import { IconDocument, IconExternal } from "~/components/icones";
import { MetricCard, Section, Badge, CollapsibleText, PageTitle } from "~/components/ui";
import { fetchFront } from "~/server/frentes.server";
import { withCache } from "~/lib/cache-cliente";
import { data, deputyName, number, partyState } from "~/lib/formato";
import { routeId, externalLink } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { previewDescription, frontPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  return { frente: await fetchFront(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frente", args);

export default function ParliamentaryFrontPage({ loaderData }: Route.ComponentProps) {
  const { frente: f } = loaderData;
  const preview = frontPreview(f);
  const members = [...f.membros].sort(
    (a, b) =>
      Number(/membro/i.test(a.cargo ?? "membro")) - Number(/membro/i.test(b.cargo ?? "membro")) ||
      deputyName(a.deputado).localeCompare(deputyName(b.deputado)),
  );

  return (
    <>
      <PageMeta titulo={f.titulo} descricao={previewDescription(preview)} imagem={previewImage("frentes", f.id, preview)} />
      <PageTitle
        sobretitulo={`Frente parlamentar · ${f.legislatura}ª legislatura`}
        titulo={f.titulo}
        voltar={{ href: "/frentes", texto: "Frentes parlamentares" }}
        acoes={
          externalLink(f.urlDocumento) ? (
            <a href={externalLink(f.urlDocumento)} target="_blank" rel="noreferrer" className="botao">
              <IconDocument /> Documento de criação <IconExternal className="size-3" />
            </a>
          ) : undefined
        }
      />

      <div className="space-y-6">
        <div className="grade-12">
          <MetricCard className="s3" rotulo="Deputados membros" valor={number(f.membros.length)} />
          <MetricCard
            className="s3"
            rotulo="Coordenação"
            valor={<span className="text-lg">{f.coordenador ? deputyName(f.coordenador) : "—"}</span>}
            detalhe={f.coordenador ? partyState(f.coordenador) : undefined}
          />
          <MetricCard className="s6" rotulo="Criação" valor={<span className="text-lg">{data(f.criacao)}</span>} detalhe={f.telefone ? `Telefone ${f.telefone}` : undefined} />
        </div>

        <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
          <Section titulo="Membros por partido" descricao="Partido atual de cada deputado.">
            <HorizontalBars
              cor="bg-slate-500/70 dark:bg-slate-400/60"
              barras={f.porPartido.map((p) => ({ chave: p.partido, rotulo: p.partido, valor: p.membros, texto: number(p.membros) }))}
            />
          </Section>

          <Section titulo="Membros">
            <ul className="grid max-h-[40rem] gap-x-6 gap-y-1.5 overflow-y-auto text-sm sm:grid-cols-2">
              {members.map((m) => (
                <li key={m.deputado.id} className="flex items-center justify-between gap-2">
                  <DeputyLink deputado={m.deputado} />
                  {m.cargo && !/membro/i.test(m.cargo) && <Badge tom="destaque">{m.cargo}</Badge>}
                </li>
              ))}
            </ul>
          </Section>
        </div>

        {f.situacao && (
          <Section titulo="Histórico do registro" descricao="Como publicado pela Câmara.">
            <CollapsibleText texto={f.situacao} linhas={3} />
          </Section>
        )}
      </div>
      <HowToCite titulo={f.titulo} recursos={SOURCES.frentes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
