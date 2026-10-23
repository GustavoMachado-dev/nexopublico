import { Link } from "react-router";
import type { Route } from "./+types/orgao";
import { LinkDeputado } from "~/components/deputado";
import { Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, ComoCalculamos, Secao, Selo, TituloPagina } from "~/components/ui";
import { FiltroRapido, opcoesAnos } from "~/components/filtros";
import { buscarOrgao } from "~/server/orgaos.server";
import { comCache } from "~/lib/cache-cliente";
import { data, numero, percentual } from "~/lib/formato";
import type { OrgaoDetalhe } from "~/types/orgaos";
import { idDaRota } from "~/lib/url";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaOrgao } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";
import { anosDisponiveis } from "~/server/referencias.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const ano = new URL(request.url).searchParams.get("ano");
  const [orgao, anos] = await Promise.all([buscarOrgao(request, id, ano), anosDisponiveis("eventos")]);
  return { orgao, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("orgao", args);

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
  const previa = previaOrgao(o);
  const membros = [...o.membros].sort((a, b) => PESO(a.cargo) - PESO(b.cargo) || (a.deputado.nome ?? "").localeCompare(b.deputado.nome ?? ""));

  return (
    <>
      <MetaPagina
        titulo={`${o.sigla} — ${o.apelido ?? o.nome}`}
        descricao={descricaoPrevia(previa)}
        imagem={imagemPrevia("orgaos", o.id, previa, { ano: o.ano })}
      />
      <TituloPagina
        sobretitulo={[o.tipo, o.situacao].filter(Boolean).join(" · ")}
        titulo={o.sigla}
        descricao={o.nome}
        voltar={{ href: "/orgaos", texto: "Comissões e órgãos" }}
        acoes={
          <FiltroRapido
            nome="ano"
            rotulo="Ano"
            valor={String(o.ano)}
            opcoes={opcoesAnos(anos)}
            colunas={4}
          />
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
      <ComoCitar titulo={`${o.sigla} — ${o.apelido ?? o.nome} em ${o.ano}`} recursos={[...FONTES.orgaos, ...FONTES.eventos]} anos={[o.ano]} efetivos={{ ano: o.ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
