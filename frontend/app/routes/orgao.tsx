import { Link } from "react-router";
import type { Route } from "./+types/orgao";
import { DeputyLink } from "~/components/deputado";
import { Table, type Column } from "~/components/tabela";
import { MetricCard, HowWeCalculate, Section, Badge, PageTitle } from "~/components/ui";
import { QuickFilter, yearOptions } from "~/components/filtros";
import { fetchBody } from "~/server/orgaos.server";
import { withCache } from "~/lib/cache-cliente";
import { data, number, percentage } from "~/lib/formato";
import type { LegislativeBodyDetail } from "~/types/orgaos";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { previewDescription, bodyPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";
import { availableYears } from "~/server/referencias.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const year = new URL(request.url).searchParams.get("ano");
  const [body, years] = await Promise.all([fetchBody(request, id, year), availableYears("eventos")]);
  return { orgao: body, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("orgao", args);

type Member = LegislativeBodyDetail["membros"][number];

const WEIGHT = (role: string | null) =>
  !role ? 9 : /^presidente/i.test(role) ? 0 : /vice/i.test(role) ? 1 : /titular/i.test(role) ? 3 : /suplente/i.test(role) ? 4 : 2;

const columns: Column<Member>[] = [
  { titulo: "Deputado", principal: true, celula: (m) => <DeputyLink deputado={m.deputado} /> },
  {
    titulo: "Cargo",
    celula: (m) => (m.cargo ? <Badge tom={WEIGHT(m.cargo) <= 2 ? "destaque" : "neutro"}>{m.cargo}</Badge> : "—"),
  },
  { titulo: "Desde", celula: (m) => <span className="tabular-nums">{data(m.desde)}</span> },
];

export default function LegislativeBodyPage({ loaderData }: Route.ComponentProps) {
  const { orgao: o, anos: years } = loaderData;
  const preview = bodyPreview(o);
  const members = [...o.membros].sort((a, b) => WEIGHT(a.cargo) - WEIGHT(b.cargo) || (a.deputado.nome ?? "").localeCompare(b.deputado.nome ?? ""));

  return (
    <>
      <PageMeta
        titulo={`${o.sigla} — ${o.apelido ?? o.nome}`}
        descricao={previewDescription(preview)}
        imagem={previewImage("orgaos", o.id, preview, { ano: o.ano })}
      />
      <PageTitle
        sobretitulo={[o.tipo, o.situacao].filter(Boolean).join(" · ")}
        titulo={o.sigla}
        descricao={o.nome}
        voltar={{ href: "/orgaos", texto: "Comissões e órgãos" }}
        acoes={
          <QuickFilter
            nome="ano"
            rotulo="Ano"
            valor={String(o.ano)}
            opcoes={yearOptions(years)}
            colunas={4}
          />
        }
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <MetricCard rotulo="Membros atuais" valor={number(o.membros.length)} detalhe={o.sala ?? undefined} />
          <MetricCard
            rotulo={`Reuniões em ${o.ano}`}
            valor={number(o.reunioesRealizadas)}
            detalhe={`realizadas · ${number(o.reunioesCanceladas)} canceladas`}
          />
          <MetricCard rotulo="Presença média" valor={percentage(o.presencaMedia)} detalhe={`nas reuniões de ${o.ano}`} metrica="presencaReunioes" />
          <MetricCard rotulo="Proposições aguardando" valor={number(o.proposicoesAguardando)} detalhe="com a última movimentação para este órgão" />
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <Section titulo="Membros" descricao="Presidência primeiro; depois titulares e suplentes.">
            <div className="max-h-[36rem] overflow-y-auto">
              <Table itens={members} colunas={columns} chave={(m, i) => `${m.deputado.id}-${i}`} legenda="Membros" />
            </div>
          </Section>

          <Section
            titulo="Paradas há mais tempo"
            descricao={
              <span className="inline-flex items-center gap-1">
                Proposições cuja última movimentação foi para este órgão. <HowWeCalculate metrica="tramitacao" />
              </span>
            }
          >
            {o.maisTempoParadas.length === 0 ? (
              <p className="suave text-sm">Nenhuma proposição aguardando.</p>
            ) : (
              <ol className="divide-y divide-slate-200 text-sm dark:divide-slate-700">
                {o.maisTempoParadas.map((p) => (
                  <li key={p.proposicao.id} className="flex items-start justify-between gap-3 py-2">
                    <div className="min-w-0">
                      <Link to={`/proposicoes/${p.proposicao.id}`} className="link">
                        {p.proposicao.titulo}
                      </Link>
                      {p.proposicao.ementa && <p className="suave line-clamp-2 text-xs">{p.proposicao.ementa}</p>}
                    </div>
                    <div className="shrink-0 text-right">
                      <div className="font-semibold tabular-nums">{number(p.dias)} dias</div>
                      <div className="suave text-xs tabular-nums">desde {data(p.desde)}</div>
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
      <HowToCite titulo={`${o.sigla} — ${o.apelido ?? o.nome} em ${o.ano}`} recursos={[...SOURCES.orgaos, ...SOURCES.eventos]} anos={[o.ano]} efetivos={{ ano: o.ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
