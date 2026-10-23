import { Suspense } from "react";
import { Await, Link, Outlet, useLocation, useRouteLoaderData, useSearchParams, type ShouldRevalidateFunctionArgs } from "react-router";
import type { loader as rootLoader } from "~/root";
import type { Route } from "./+types/layout";
import { Avatar } from "~/components/deputado";
import { IconeAtuacao, IconeComparar, IconeExterno, IconeGastos, IconeProposicoes, IconeTrajetoria, IconeVotacoes } from "~/components/icones";
import { FiltroRapido } from "~/components/filtros";
import { Abas, BarraPagina, CartaoMetrica, CopiarTexto, Esqueleto, MenuAcoes, Selo, ValorIndicador, baseIndicador } from "~/components/ui";
import { BotaoSeguir } from "~/components/conta";
import { LinkRelatorio } from "~/components/relatorio";
import { estaSeguindo } from "~/lib/conta.server";
import { buscarDeputado, buscarDistribuicao, buscarSemelhantes } from "~/server/deputados.server";
import { BarrasComparadas, Regua } from "~/components/comparacao";
import { referencias } from "~/server/referencias.server";
import { data, moedaCompacta, nomeDeputado, numero, partidoUf, percentual } from "~/lib/formato";
import { seMudou } from "~/lib/revalidacao";
import { idDaRota, inteiro } from "~/lib/url";
import { imagemPrevia, LinkFeed, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaDeputado } from "~/lib/compartilhamento";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const legislatura = inteiro(new URL(request.url).searchParams.get("legislatura"));

  // A lista de semelhantes depende da matriz de votos (pode demorar na primeira vez): chega depois.
  const semelhantes = buscarSemelhantes(request, id, legislatura ?? null, 6);
  semelhantes.catch(() => {});
  const [perfil, refs, seguindo] = await Promise.all([buscarDeputado(request, id, legislatura), referencias(), estaSeguindo(request, "DEPUTADO", id)]);
  // Para as réguas dos cartões; sem ela, os cartões ficam só com os números.
  const distribuicao = await buscarDistribuicao(perfil.legislatura).catch(() => null);

  // Legislaturas do deputado que existem na base (para o seletor).
  const legislaturas = refs.legislaturas
    .map((l) => l.id)
    .filter((l) => l >= (perfil.legislaturaInicial ?? perfil.legislatura) && l <= (perfil.legislaturaFinal ?? perfil.legislatura));

  return { perfil, semelhantes, legislaturas, seguindo, distribuicao };
}

export function shouldRevalidate(args: ShouldRevalidateFunctionArgs) {
  return seMudou(args, ["legislatura"]);
}

export default function Deputado({ loaderData }: Route.ComponentProps) {
  const { perfil: p, semelhantes, legislaturas, seguindo, distribuicao: dist } = loaderData;
  const m = p.metricas;
  const camara = p.comparacao.camara;
  const partido = p.comparacao.partido;
  const mandato = p.mandatoAtual;
  const siglaPartido = mandato?.partido ?? "partido";
  const periodo = `${p.legislatura}ª legislatura`;
  const previa = previaDeputado(p);
  const { pathname } = useLocation();
  const atualizadoEm = useRouteLoaderData<typeof rootLoader>("root")?.atualizadoEm;
  const [busca] = useSearchParams();
  const sufixo = busca.get("legislatura") ? `?legislatura=${busca.get("legislatura")}` : "";
  const base = `/deputados/${p.id}`;
  const taxaLei = m.proposicoesApresentadas > 0 ? (m.proposicoesTransformadas / m.proposicoesApresentadas) * 100 : null;

  const comparar = (camaraValor: string, partidoValor: string | null) => [
    { rotulo: "Câmara", valor: camaraValor },
    ...(partidoValor != null ? [{ rotulo: siglaPartido, valor: partidoValor }] : []),
  ];

  // Régua de um indicador: só com a distribuição e com base suficiente (abaixo dela, o valor já vem esmaecido).
  const regua = (valores: number[] | undefined, valor: number | null, camaraM: number | null, partidoM: number | null | undefined, formatar: (v: number) => string, total = 99) =>
    dist && valores && valor != null && total >= 20 ? (
      <Regua valores={valores} valor={valor} medianaCamara={camaraM} medianaPartido={partidoM ?? null} siglaPartido={siglaPartido} formatar={formatar} />
    ) : undefined;
  const pct = (v: number) => percentual(v, 0);

  return (
    <>
      <MetaPagina
        titulo={`${p.nome} (${partidoUf({ partido: mandato?.partido ?? null, uf: mandato?.uf ?? null })})`}
        descricao={descricaoPrevia(previa)}
        imagem={imagemPrevia("deputados", p.id, previa, { legislatura: p.legislatura })}
        feed={{ caminho: `/feeds/deputados/${p.id}.xml`, titulo: `${p.nome}: votos e proposições` }}
      />

      <BarraPagina
        trilha={[{ href: "/deputados", texto: "Deputados" }, { texto: p.nome }]}
        acoes={
          <>
            <BotaoSeguir tipo="DEPUTADO" alvo={p.id} seguindo={seguindo} principal descricao={`Receber por e-mail os votos e as proposições de ${p.nome}.`} />
            <Link to={`/deputados/comparar?ids=${p.id}`} className="botao">
              <IconeComparar /> Comparar
            </Link>
            <LinkRelatorio recortes={[`deputado:${p.id}`, `gastos-deputado:${p.id}`]} />
            <MenuAcoes>
              <LinkFeed caminho={`/feeds/deputados/${p.id}.xml`} descricao={`Os votos e as proposições mais recentes de ${p.nome}.`} className="item-menu" />
              <CopiarTexto texto="Copiar link do perfil" className="item-menu" />
              <a href={`https://www.camara.leg.br/deputados/${p.id}`} target="_blank" rel="noreferrer" className="item-menu">
                <IconeExterno /> Página na Câmara
              </a>
            </MenuAcoes>
          </>
        }
      />

      {/* Grade 3:6:9: identificação 9 + mandato 3; métricas 6 + 3 + 3 e 3 + 3 + 6, espelhadas. */}
      <div className="grade-12 mb-6">
        <div className="cartao s9 flex flex-col gap-6 p-3 sm:flex-row sm:items-center sm:p-6">
          <Avatar nome={p.nome} urlFoto={p.urlFoto} tamanho="g" />
          <div className="flex min-w-0 flex-col gap-1.5">
            <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl">{p.nome}</h1>
            <div className="flex flex-wrap items-center gap-2 text-sm">
              {mandato && (
                <span className="font-medium">
                  {mandato.partido ?? "Sem partido"} · {mandato.uf}
                </span>
              )}
              {mandato?.situacao && <Selo tom={mandato.situacao === "Exercício" ? "destaque" : "neutro"}>{mandato.situacao}</Selo>}
              {mandato?.condicao && <Selo>{mandato.condicao}</Selo>}
              {p.falecimento && <Selo>Falecido em {data(p.falecimento)}</Selo>}
            </div>
            <p className="suave text-sm">
              {p.nomeCivil && <>Nome civil: {p.nomeCivil}. </>}
              {p.naturalidade?.municipio && (
                <>
                  Natural de {p.naturalidade.municipio}
                  {p.naturalidade.uf && `-${p.naturalidade.uf}`}.
                </>
              )}
            </p>
            <div className="flex flex-wrap gap-x-3 gap-y-1 text-sm">
              {p.email && (
                <a href={`mailto:${p.email}`} className="link">
                  {p.email}
                </a>
              )}
              {p.website && <LinkExterno href={p.website}>Site</LinkExterno>}
              {p.redesSociais.map((r) => (
                <LinkExterno key={r} href={r}>
                  {nomeRede(r)}
                </LinkExterno>
              ))}
            </div>
          </div>
        </div>

        {/* Abaixo de xl, a linha inteira: em meia linha sobraria um vazio ao lado. */}
        <div className="cartao col-span-12 flex flex-col gap-3 p-3 sm:p-6 xl:col-span-3">
          <span className="rotulo text-[11px]">Legislatura</span>
          {legislaturas.length > 1 ? (
            <FiltroRapido
              nome="legislatura"
              rotulo="Legislatura"
              rotuloVisivel={false}
              action={pathname}
              valor={String(p.legislatura)}
              opcoes={legislaturas.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
            />
          ) : (
            <span className="text-sm font-medium">{p.legislatura}ª legislatura</span>
          )}
          <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
            <div className="flex flex-wrap justify-between gap-x-3">
              <dt className="suave">Na Câmara desde</dt>
              <dd className="font-medium tabular-nums">{p.legislaturaInicial ?? p.legislatura}ª legislatura</dd>
            </div>
            {atualizadoEm && (
              <div className="flex flex-wrap justify-between gap-x-3">
                <dt className="suave">Dados até</dt>
                <dd className="font-medium tabular-nums">{data(atualizadoEm)}</dd>
              </div>
            )}
          </dl>
        </div>

        <section aria-label="Métricas" className="contents">
          <CartaoMetrica
            className="col-span-12 xl:col-span-6"
            rotulo="Gasto da cota"
            valor={moedaCompacta(m.gasto)}
            detalhe={`${numero(m.lancamentos)} lançamentos na legislatura`}
            comparacoes={comparar(moedaCompacta(camara.gasto), partido ? moedaCompacta(partido.gasto) : null)}
            tituloComparacoes="Medianas"
            grafico={regua(dist?.gasto, m.gasto, camara.gasto, partido?.gasto, moedaCompacta)}
            metrica="gasto"
            periodo={periodo}
          />
          <CartaoMetrica
            className="col-span-6 xl:col-span-3"
            rotulo="Presença em votações"
            valor={<ValorIndicador indicador={m.presencaVotacoes} />}
            detalhe={baseIndicador(m.presencaVotacoes)}
            comparacoes={comparar(percentual(camara.presencaVotacoes), partido ? percentual(partido.presencaVotacoes) : null)}
            tituloComparacoes="Medianas"
            grafico={regua(dist?.presencaVotacoes, m.presencaVotacoes.percentual, camara.presencaVotacoes, partido?.presencaVotacoes, pct, m.presencaVotacoes.total)}
            metrica="presencaVotacoes"
            periodo={periodo}
          />
          <CartaoMetrica
            className="col-span-6 xl:col-span-3"
            rotulo="Fidelidade partidária"
            valor={<ValorIndicador indicador={m.fidelidadePartidaria} />}
            detalhe={baseIndicador(m.fidelidadePartidaria)}
            comparacoes={comparar(percentual(camara.fidelidadePartidaria), partido ? percentual(partido.fidelidadePartidaria) : null)}
            tituloComparacoes="Medianas"
            grafico={regua(dist?.fidelidadePartidaria, m.fidelidadePartidaria.percentual, camara.fidelidadePartidaria, partido?.fidelidadePartidaria, pct, m.fidelidadePartidaria.total)}
            metrica="fidelidadePartidaria"
            periodo={periodo}
          />
          <CartaoMetrica
            className="col-span-6 xl:col-span-3"
            rotulo="Alinhamento com o governo"
            valor={<ValorIndicador indicador={m.alinhamentoGoverno} />}
            detalhe={baseIndicador(m.alinhamentoGoverno)}
            comparacoes={comparar(percentual(camara.alinhamentoGoverno), partido ? percentual(partido.alinhamentoGoverno) : null)}
            tituloComparacoes="Medianas"
            grafico={regua(dist?.alinhamentoGoverno, m.alinhamentoGoverno.percentual, camara.alinhamentoGoverno, partido?.alinhamentoGoverno, pct, m.alinhamentoGoverno.total)}
            metrica="alinhamentoGoverno"
            periodo={periodo}
          />
          <CartaoMetrica
            className="col-span-6 xl:col-span-3"
            rotulo="Presença em reuniões"
            valor={<ValorIndicador indicador={m.presencaReunioes} />}
            detalhe={baseIndicador(m.presencaReunioes)}
            comparacoes={comparar(percentual(camara.presencaReunioes), partido ? percentual(partido.presencaReunioes) : null)}
            tituloComparacoes="Medianas"
            grafico={regua(dist?.presencaReunioes, m.presencaReunioes.percentual, camara.presencaReunioes, partido?.presencaReunioes, pct, m.presencaReunioes.total)}
            metrica="presencaReunioes"
            periodo={periodo}
          />
          <CartaoMetrica
            className="col-span-12 xl:col-span-6"
            rotulo="Proposições apresentadas"
            valor={numero(m.proposicoesApresentadas)}
            detalhe={`${numero(m.proposicoesTransformadas)} viraram lei${taxaLei != null ? ` (${percentual(taxaLei)})` : ""}`}
            grafico={
              <BarrasComparadas
                itens={[
                  { rotulo: "Este deputado", valor: m.proposicoesApresentadas, destaque: true },
                  ...(camara.proposicoesApresentadas != null ? [{ rotulo: "Mediana da Câmara", valor: camara.proposicoesApresentadas }] : []),
                  ...(partido?.proposicoesApresentadas != null ? [{ rotulo: `Mediana do ${siglaPartido}`, valor: partido.proposicoesApresentadas }] : []),
                ]}
                formatar={numero}
              />
            }
            metrica="proposicoesApresentadas"
            periodo={periodo}
          />
        </section>
      </div>

      <Abas
        abas={[
          { href: base + sufixo, titulo: "Gastos", icone: IconeGastos, ativa: pathname === base },
          { href: `${base}/votacoes${sufixo}`, titulo: "Votações", icone: IconeVotacoes, ativa: pathname.endsWith("/votacoes") },
          { href: `${base}/proposicoes${sufixo}`, titulo: "Proposições", icone: IconeProposicoes, ativa: pathname.endsWith("/proposicoes") },
          { href: `${base}/atuacao${sufixo}`, titulo: "Atuação", icone: IconeAtuacao, ativa: pathname.endsWith("/atuacao") },
          { href: `${base}/trajetoria${sufixo}`, titulo: "Trajetória", icone: IconeTrajetoria, ativa: pathname.endsWith("/trajetoria") },
        ]}
      />
      <div className="pt-6">
        <Outlet />
      </div>

      <section className="cartao mt-6 p-3 sm:p-6" aria-labelledby="semelhantes">
        <h2 id="semelhantes" className="font-semibold">
          Deputados que mais votam parecido
        </h2>
        <p className="suave mb-4 text-sm">Concordância nas votações nominais do Plenário em que os dois votaram Sim ou Não.</p>
        <Suspense fallback={<Esqueleto className="h-24" />}>
          <Await resolve={semelhantes} errorElement={<p className="suave text-sm">Não foi possível calcular agora.</p>}>
            {(lista) =>
              lista.length === 0 ? (
                <p className="suave text-sm">Sem votações suficientes em comum para comparar.</p>
              ) : (
                <ul className="grid gap-3 sm:grid-cols-2">
                  {lista.map((s) => (
                    <li key={s.deputado.id} className="flex items-center gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700">
                      <div className="min-w-0 flex-1">
                        <Link to={`/deputados/${s.deputado.id}`} className="link block truncate">
                          {nomeDeputado(s.deputado)}
                        </Link>
                        <span className="suave text-xs">
                          {partidoUf(s.deputado) || "—"} · {numero(s.votacoesEmComum)} votações em comum
                        </span>
                      </div>
                      <div className="text-right">
                        <div className="font-semibold tabular-nums">
                          {s.concordancia == null ? <span className="suave text-sm font-normal">sem dados</span> : percentual(s.concordancia)}
                        </div>
                        <Link to={`/deputados/comparar?ids=${p.id}&ids=${s.deputado.id}`} className="link text-xs">
                          comparar
                        </Link>
                      </div>
                    </li>
                  ))}
                </ul>
              )
            }
          </Await>
        </Suspense>
      </section>
    </>
  );
}

function LinkExterno({ href, children }: { href: string; children: React.ReactNode }) {
  const url = /^https?:\/\//.test(href) ? href : `https://${href}`;
  return (
    <a href={url} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
      {children} <IconeExterno className="size-3" />
    </a>
  );
}

function nomeRede(url: string) {
  const host = url.replace(/^https?:\/\/(www\.)?/, "").split("/")[0].toLowerCase();
  if (host.includes("instagram")) return "Instagram";
  if (host.includes("facebook")) return "Facebook";
  if (host.includes("twitter") || host === "x.com") return "X (Twitter)";
  if (host.includes("youtube") || host.includes("youtu.be")) return "YouTube";
  if (host.includes("tiktok")) return "TikTok";
  if (host.includes("linkedin")) return "LinkedIn";
  return host;
}

export { ErrorBoundary } from "~/lib/rota";
