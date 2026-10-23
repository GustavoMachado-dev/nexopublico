import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Route } from "./+types/votacao";
import { Selecao } from "~/components/controles";
import { LinkDeputado } from "~/components/deputado";
import { BarraIndice, COR_VOTO, corVoto, Legenda, MarcaVoto } from "~/components/graficos";
import { ComoCalculamos, Secao, SeloResultado, TituloPagina } from "~/components/ui";
import { buscarVotacao } from "~/server/votacoes.server";
import { comCache } from "~/lib/cache-cliente";
import { data, dataHora, indice, nomeDeputado } from "~/lib/formato";
import { tituloVotacao } from "~/lib/votacao";
import type { VotoIndividual } from "~/types/votacoes";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaVotacao } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";
import { PlacarVotacao, placarDaVotacao } from "~/components/votacao";
import { Incorporar } from "~/components/incorporar";
import { LinkRelatorio } from "~/components/relatorio";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = (params.id ?? "").slice(0, 30);
  return { votacao: await buscarVotacao(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("votacao", args);

const ORDEM_VOTOS = ["Sim", "Não", "Abstenção", "Obstrução"];

export default function VotacaoPagina({ loaderData }: Route.ComponentProps) {
  const { votacao: v } = loaderData;
  const previa = previaVotacao(v);
  const placar = placarDaVotacao(v);
  const partidos = [...v.partidos].sort((a, b) => b.sim + b.nao + b.abstencao + b.obstrucao - (a.sim + a.nao + a.abstencao + a.obstrucao));
  // Pelo projeto em jogo ("PLP 128/2025"), com o tipo da votação ("Destaque de Emenda (DTQ 11/0)") ao lado.
  const nome = tituloVotacao(v.proposicao, v.proposicoesAfetadas);
  const titulo = nome.principal ?? `Votação ${v.id}`;
  const ementa = (v.proposicoesAfetadas.find((p) => p.titulo === nome.principal) ?? v.proposicao)?.ementa;

  return (
    <>
      <MetaPagina titulo={`${titulo} — votação de ${data(v.data)}`} descricao={descricaoPrevia(previa)} imagem={imagemPrevia("votacoes", v.id, previa)} />
      <TituloPagina
        sobretitulo={[v.orgao?.nome ?? "Votação", dataHora(v.registro ?? v.data), nome.detalhe].filter(Boolean).join(" · ")}
        titulo={titulo}
        descricao={
          <div className="flex flex-col gap-3">
            {ementa && nome.detalhe && <p className="line-clamp-3">{ementa}</p>}
            <p className="flex flex-wrap items-center gap-2">
              <SeloResultado resultado={v.resultado} />
              <span>{v.descricao}</span>
            </p>
          </div>
        }
        voltar={{ href: "/votacoes", texto: "Votações" }}
        acoes={<LinkRelatorio recortes={[`votacao:${v.id}`]} />}
      />

      <div className="space-y-6">
        {placar ? (
          <Secao titulo="Placar">
            <PlacarVotacao placar={placar} />
            <Incorporar caminho={`/incorporar/votacoes/${v.id}`} titulo={`${titulo} — votação de ${data(v.data)}`} altura={300} />
          </Secao>
        ) : (
          <Secao>
            <p className="text-sm">
              Votação <strong>simbólica</strong>: os deputados não registram voto individual, só o resultado é publicado.
            </p>
          </Secao>
        )}

        {(v.proposicao || v.proposicoesAfetadas.length > 0) && (
          <Secao titulo="Proposições">
            <ul className="space-y-2 text-sm">
              {v.proposicao && (
                <li>
                  <span className="suave">Votada: </span>
                  <Link to={`/proposicoes/${v.proposicao.id}`} className="link">
                    {v.proposicao.titulo}
                  </Link>
                  {v.proposicao.ementa && <p className="suave">{v.proposicao.ementa}</p>}
                </li>
              )}
              {v.proposicoesAfetadas
                .filter((p) => p.id !== v.proposicao?.id)
                .map((p) => (
                  <li key={p.id}>
                    <span className="suave">Afetada: </span>
                    <Link to={`/proposicoes/${p.id}`} className="link">
                      {p.titulo}
                    </Link>
                    {p.ementa && <p className="suave">{p.ementa}</p>}
                  </li>
                ))}
            </ul>
          </Secao>
        )}

        {v.nominal && (
          <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
            <Secao titulo="Orientações" descricao="O que cada bancada e o Governo recomendaram.">
              {v.orientacoes.length === 0 ? (
                <p className="suave text-sm">Sem orientações publicadas (só existem no Plenário).</p>
              ) : (
                <ul className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
                  {v.orientacoes.map((o) => (
                    <li key={o.bancada} className="flex justify-between gap-3 py-1.5">
                      <span className={/governo/i.test(o.bancada) ? "font-semibold" : ""}>{o.bancada}</span>
                      <MarcaVoto voto={o.orientacao} />
                    </li>
                  ))}
                </ul>
              )}
            </Secao>

            <Secao
              titulo="Votos por partido"
              descricao={
                <span className="inline-flex items-center gap-1">
                  Coesão: 0 = bancada dividida ao meio, 1 = todos votaram igual. <ComoCalculamos metrica="coesao" />
                </span>
              }
            >
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
                      <th className="py-2 pr-2 font-medium">Partido</th>
                      <th className="px-2 text-right font-medium">Sim</th>
                      <th className="px-2 text-right font-medium">Não</th>
                      <th className="hidden px-2 text-right font-medium sm:table-cell">Abst.</th>
                      <th className="hidden px-2 text-right font-medium sm:table-cell">Obstr.</th>
                      <th className="px-2 font-medium">Orientou</th>
                      <th className="px-2 text-right font-medium">Coesão</th>
                    </tr>
                  </thead>
                  <tbody>
                    {partidos.map((p) => (
                      <tr key={p.partido} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                        <td className="py-1.5 pr-2 font-medium">{p.partido}</td>
                        <td className="px-2 text-right tabular-nums">{p.sim}</td>
                        <td className="px-2 text-right tabular-nums">{p.nao}</td>
                        <td className="hidden px-2 text-right tabular-nums sm:table-cell">{p.abstencao}</td>
                        <td className="hidden px-2 text-right tabular-nums sm:table-cell">{p.obstrucao}</td>
                        <td className="px-2">
                          <MarcaVoto voto={p.orientacao} />
                        </td>
                        <td className="px-2">
                          <BarraIndice valor={p.coesao} texto={indice(p.coesao)} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Secao>
          </div>
        )}

        {v.nominal && v.votos.length > 0 && <GradeVotos votos={v.votos} />}

        {v.dissidentes.length > 0 && (
          <Secao titulo="Dissidentes" descricao="Votaram diferente da orientação Sim ou Não do próprio partido.">
            <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
              {v.dissidentes.map((d) => (
                <li key={d.deputado.id} className="flex items-center justify-between gap-2">
                  <LinkDeputado deputado={d.deputado} />
                  <MarcaVoto voto={d.voto} />
                </li>
              ))}
            </ul>
          </Secao>
        )}
      </div>
      <ComoCitar titulo={`${titulo} — votação de ${data(v.data)}`} recursos={[...FONTES.votacoes, ...FONTES.deputados]} anos={[Number(v.data.slice(0, 4))]} />
    </>
  );
}

/**
 * Um quadrado por deputado, agrupados pelo voto ou, com ?agrupar=partido, uma linha por partido (do maior ao
 * menor) com os votos em ordem. Filtro por partido (no agrupamento por voto) e destaque por nome.
 */
function GradeVotos({ votos }: { votos: VotoIndividual[] }) {
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
  const porPartido = busca.get("agrupar") === "partido";
  const [partido, setPartido] = useState("");
  const [nome, setNome] = useState("");
  const partidos = useMemo(() => [...new Set(votos.map((v) => v.deputado.partido ?? "Sem partido"))].sort(), [votos]);
  const termo = nome.trim().toLocaleLowerCase("pt-BR");

  const grupos = useMemo(() => {
    const mapa = new Map<string, VotoIndividual[]>();
    for (const v of votos) {
      const sigla = v.deputado.partido ?? "Sem partido";
      if (!porPartido && partido && sigla !== partido) continue;
      const chave = porPartido ? sigla : v.voto;
      const lista = mapa.get(chave) ?? [];
      lista.push(v);
      mapa.set(chave, lista);
    }
    const entradas = [...mapa.entries()];
    if (!porPartido) return entradas.sort((a, b) => indiceVoto(a[0]) - indiceVoto(b[0]));
    for (const [, lista] of entradas) lista.sort((a, b) => indiceVoto(a.voto) - indiceVoto(b.voto));
    return entradas.sort((a, b) => b[1].length - a[1].length || a[0].localeCompare(b[0]));
  }, [votos, partido, porPartido]);

  const quadrados = (lista: VotoIndividual[]) => (
    <ul className="flex flex-wrap gap-1">
      {lista.map((v) => {
        const nomeDep = nomeDeputado(v.deputado);
        const destacado = termo.length >= 2 && nomeDep.toLocaleLowerCase("pt-BR").includes(termo);
        return (
          <li key={v.deputado.id}>
            <Link
              to={`/deputados/${v.deputado.id}`}
              title={`${nomeDep} (${v.deputado.partido ?? "sem partido"}): ${v.voto}`}
              className={`block size-4 rounded-[3px] ${corVoto(v.voto)} ${termo.length >= 2 && !destacado ? "opacity-20" : ""} ${
                destacado ? "ring-2 ring-slate-900 ring-offset-1 dark:ring-white dark:ring-offset-slate-900" : "hover:ring-2 hover:ring-slate-400"
              }`}
            >
              <span className="sr-only">
                {nomeDep}, {v.deputado.partido}: {v.voto}
              </span>
            </Link>
          </li>
        );
      })}
    </ul>
  );

  return (
    <Secao
      titulo="Como cada deputado votou"
      descricao={
        porPartido
          ? "Uma linha por partido, do maior ao menor; ao lado, os votos Sim e Não. As cores indicam o voto, nunca o partido."
          : "Cada quadrado é um deputado, agrupado pelo voto (as cores indicam o voto, nunca o partido). Passe o mouse para ver o nome; clique para abrir o perfil."
      }
      acoes={
        <>
          <div className="trilho-segmentos" role="group" aria-label="Agrupar">
            <Link to={linkCom({ agrupar: null })} preventScrollReset replace className="segmento" aria-current={!porPartido ? "true" : undefined}>
              Por voto
            </Link>
            <Link to={linkCom({ agrupar: "partido" })} preventScrollReset replace className="segmento" aria-current={porPartido ? "true" : undefined}>
              Por partido
            </Link>
          </div>
          {!porPartido && (
            <Selecao
              rotulo="Filtrar por partido"
              rotuloVisivel={false}
              disposicao="linha"
              todos="Todos os partidos"
              valor={partido}
              aoMudar={setPartido}
              opcoes={partidos.map((p) => ({ valor: p, texto: p }))}
            />
          )}
          <input
            type="search"
            value={nome}
            onChange={(e) => setNome(e.target.value)}
            placeholder="Destacar pelo nome"
            className="campo w-44 py-1.5"
            aria-label="Destacar deputado pelo nome"
          />
        </>
      }
    >
      {porPartido ? (
        <ul className="flex flex-col gap-1.5">
          {grupos.map(([sigla, lista]) => (
            <li key={sigla} className="grid grid-cols-[9rem_1fr] items-start gap-3">
              <span className="flex items-baseline justify-between gap-2 text-sm">
                <span className="truncate font-medium" title={sigla}>
                  {sigla}
                </span>
                <span className="suave text-xs whitespace-nowrap tabular-nums">
                  {lista.filter((v) => v.voto === "Sim").length}–{lista.filter((v) => v.voto === "Não").length}
                </span>
              </span>
              {quadrados(lista)}
            </li>
          ))}
        </ul>
      ) : (
        <div className="space-y-4">
          {grupos.map(([voto, lista]) => (
            <div key={voto}>
              <div className="mb-1.5 text-sm font-medium">
                {voto} <span className="suave font-normal tabular-nums">({lista.length})</span>
              </div>
              {quadrados(lista)}
            </div>
          ))}
        </div>
      )}
      <Legenda
        className="mt-6"
        itens={[...ORDEM_VOTOS, "Outro"].map((v) => ({ cor: v === "Outro" ? "bg-voto-outro" : COR_VOTO[v], rotulo: v === "Outro" ? "Outros (Art. 17 etc.)" : v }))}
      />
    </Secao>
  );
}

function indiceVoto(voto: string) {
  const i = ORDEM_VOTOS.indexOf(voto);
  return i === -1 ? ORDEM_VOTOS.length : i;
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
