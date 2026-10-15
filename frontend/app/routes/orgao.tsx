import { Form, Link } from "react-router";
import type { Route } from "./+types/orgao";
import { LinkDeputado } from "~/components/deputado";
import { ErroRota } from "~/components/estados";
import { Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, ComoCalculamos, Secao, Selo, TituloPagina } from "~/components/ui";
import { buscarOrgao } from "~/server/orgaos.server";
import { data, numero, percentual } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { OrgaoDetalhe } from "~/types/orgaos";
import { idDaRota } from "~/lib/url";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const ano = new URL(request.url).searchParams.get("ano");
  const anoAtual = new Date().getFullYear();
  const anos = Array.from({ length: 4 }, (_, i) => anoAtual - i);
  return { orgao: await buscarOrgao(request, id, ano), anos };
}

export const shouldRevalidate = seUrlMudou;

type Membro = OrgaoDetalhe["membros"][number];

const PESO = (cargo: string | null) =>
  !cargo ? 9 : /^presidente/i.test(cargo) ? 0 : /vice/i.test(cargo) ? 1 : /titular/i.test(cargo) ? 3 : /suplente/i.test(cargo) ? 4 : 2;

const colunas: Coluna<Membro>[] = [
  { titulo: "Deputado", principal: true, celula: (m) => <LinkDeputado deputado={m.deputado} /> },
  {
    titulo: "Cargo",
    celula: (m) => (m.cargo ? <Selo tom={PESO(m.cargo) <= 2 ? "destaque" : "neutro"}>{m.cargo}</Selo> : "—"),
  },
  { titulo: "Desde", celula: (m) => <span className="tabular-nums">{data(m.desde)}</span> },
];

export default function OrgaoPagina({ loaderData }: Route.ComponentProps) {
  const { orgao: o, anos } = loaderData;
  const membros = [...o.membros].sort((a, b) => PESO(a.cargo) - PESO(b.cargo) || (a.deputado.nome ?? "").localeCompare(b.deputado.nome ?? ""));

  return (
    <>
      <title>{`${o.sigla} — ${o.apelido ?? o.nome} — NexoPúblico`}</title>
      <TituloPagina
        sobretitulo={[o.tipo, o.situacao].filter(Boolean).join(" · ")}
        titulo={o.sigla}
        descricao={o.nome}
        voltar={{ href: "/orgaos", texto: "Comissões e órgãos" }}
        acoes={
          <Form method="get" className="flex items-center gap-2 text-sm">
            <label htmlFor="ano" className="suave">
              Ano
            </label>
            <select id="ano" name="ano" defaultValue={o.ano} className="campo py-1.5" onChange={(e) => e.currentTarget.form?.requestSubmit()}>
              {anos.map((a) => (
                <option key={a}>{a}</option>
              ))}
            </select>
            <noscript>
              <button className="botao">Ver</button>
            </noscript>
          </Form>
        }
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <CartaoMetrica rotulo="Membros atuais" valor={numero(o.membros.length)} detalhe={o.sala ?? undefined} />
          <CartaoMetrica
            rotulo={`Reuniões em ${o.ano}`}
            valor={numero(o.reunioesRealizadas)}
            detalhe={`realizadas · ${numero(o.reunioesCanceladas)} canceladas`}
          />
          <CartaoMetrica rotulo="Presença média" valor={percentual(o.presencaMedia)} detalhe={`nas reuniões de ${o.ano}`} metrica="presencaReunioes" />
          <CartaoMetrica rotulo="Proposições aguardando" valor={numero(o.proposicoesAguardando)} detalhe="com a última movimentação para este órgão" />
        </div>

        <div className="grid gap-6 lg:grid-cols-2">
          <Secao titulo="Membros" descricao="Presidência primeiro; depois titulares e suplentes.">
            <div className="max-h-[36rem] overflow-y-auto">
              <Tabela itens={membros} colunas={colunas} chave={(m, i) => `${m.deputado.id}-${i}`} legenda="Membros" />
            </div>
          </Secao>

          <Secao
            titulo="Paradas há mais tempo"
            descricao={
              <span className="inline-flex items-center gap-1">
                Proposições cuja última movimentação foi para este órgão. <ComoCalculamos metrica="tramitacao" />
              </span>
            }
          >
            {o.maisTempoParadas.length === 0 ? (
              <p className="suave text-sm">Nenhuma proposição aguardando.</p>
            ) : (
              <ol className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
                {o.maisTempoParadas.map((p) => (
                  <li key={p.proposicao.id} className="flex items-start justify-between gap-3 py-2">
                    <div className="min-w-0">
                      <Link to={`/proposicoes/${p.proposicao.id}`} className="link">
                        {p.proposicao.titulo}
                      </Link>
                      {p.proposicao.ementa && <p className="suave line-clamp-2 text-xs">{p.proposicao.ementa}</p>}
                    </div>
                    <div className="shrink-0 text-right">
                      <div className="font-semibold tabular-nums">{numero(p.dias)} dias</div>
                      <div className="suave text-xs tabular-nums">desde {data(p.desde)}</div>
                    </div>
                  </li>
                ))}
              </ol>
            )}
            <Link to={`/proposicoes?orgao=${o.id}&ordenarPor=ultimaTramitacao`} className="link mt-3 inline-block text-sm">
              Ver todas as proposições neste órgão
            </Link>
          </Secao>
        </div>
      </div>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
