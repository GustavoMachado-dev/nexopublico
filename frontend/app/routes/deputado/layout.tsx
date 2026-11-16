import { Suspense } from "react";
import { Await, Link, Outlet, useLocation, useRouteLoaderData, useSearchParams, type ShouldRevalidateFunctionArgs } from "react-router";
import type { loader as rootLoader } from "~/root";
import type { Route } from "./+types/layout";
import { Avatar } from "~/components/deputado";
import { IconActivity, IconCompare, IconExternal, IconSpending, IconProposals, IconTrajectory, IconVotingEvents } from "~/components/icones";
import { QuickFilter } from "~/components/filtros";
import { Tabs, PageBar, MetricCard, CopyText, Skeleton, ActionsMenu, Badge, IndicatorValue, indicatorBase } from "~/components/ui";
import { FollowButton } from "~/components/conta";
import { ReportLink } from "~/components/relatorio";
import { isFollowing } from "~/lib/conta.server";
import { fetchDeputy, fetchDistribution, fetchSimilar } from "~/server/deputados.server";
import { MetricComparison, DistributionCurve } from "~/components/comparacao";
import { references } from "~/server/referencias.server";
import { data, compactCurrency, deputyName, number, partyState, percentage } from "~/lib/formato";
import { ifChanged } from "~/lib/revalidacao";
import { routeId, integer } from "~/lib/url";
import { previewImage, FeedLink, PageMeta } from "~/components/compartilhamento";
import { previewDescription, deputyPreview } from "~/lib/compartilhamento";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const term = integer(new URL(request.url).searchParams.get("legislatura"));

  // The list of similar deputies depends on the vote matrix (may be slow the first time): it arrives later.
  const similarItems = fetchSimilar(request, id, term ?? null, 6);
  similarItems.catch(() => {});
  const [profile, refs, following] = await Promise.all([fetchDeputy(request, id, term), references(), isFollowing(request, "DEPUTADO", id)]);
  // For the cards' scales; without it, the cards show only the numbers.
  const distribution = await fetchDistribution(profile.legislatura).catch(() => null);

  // The deputy's legislative terms that exist in the database (for the selector).
  const terms = refs.legislaturas
    .map((l) => l.id)
    .filter((l) => l >= (profile.legislaturaInicial ?? profile.legislatura) && l <= (profile.legislaturaFinal ?? profile.legislatura));

  return { perfil: profile, semelhantes: similarItems, legislaturas: terms, seguindo: following, distribuicao: distribution };
}

export function shouldRevalidate(args: ShouldRevalidateFunctionArgs) {
  return ifChanged(args, ["legislatura"]);
}

export default function Deputy({ loaderData }: Route.ComponentProps) {
  const { perfil: p, semelhantes: similarItems, legislaturas: terms, seguindo: following, distribuicao: dist } = loaderData;
  const m = p.metricas;
  const chamber = p.comparacao.camara;
  const party = p.comparacao.partido;
  const mandate = p.mandatoAtual;
  const partyAcronym = mandate?.partido ?? "partido";
  const period = `${p.legislatura}ª legislatura`;
  const preview = deputyPreview(p);
  const { pathname } = useLocation();
  const updatedAt = useRouteLoaderData<typeof rootLoader>("root")?.atualizadoEm;
  const [search] = useSearchParams();
  const suffix = search.get("legislatura") ? `?legislatura=${search.get("legislatura")}` : "";
  const base = `/deputados/${p.id}`;
  const lawRate = m.proposicoesApresentadas > 0 ? (m.proposicoesTransformadas / m.proposicoesApresentadas) * 100 : null;

  const compare = (chamberValue: string, partyValue: string | null) => [
    { rotulo: "Câmara", valor: chamberValue },
    ...(partyValue != null ? [{ rotulo: partyAcronym, valor: partyValue }] : []),
  ];

  // Comparison of one metric: bars with the value and the position among deputies. With a small base (the value
  // already comes dimmed) or no value, only the medians as text.
  const comparison = (
    value: number | null,
    chamberM: number | null,
    partyM: number | null | undefined,
    scale: "percentual" | "quantidade",
    format: (v: number) => string,
    distribution: number[] | undefined,
    total = 99,
  ) =>
    value != null && total >= 20
      ? {
          grafico: (
            <MetricComparison
              valor={value}
              medianaCamara={chamberM}
              medianaPartido={partyM ?? null}
              siglaPartido={partyAcronym}
              escala={scale}
              formatar={format}
              distribuicao={distribution}
            />
          ),
        }
      : { comparacoes: compare(chamberM != null ? format(chamberM) : "—", partyM != null ? format(partyM) : null), tituloComparacoes: "Medianas" };

  return (
    <>
      <PageMeta
        titulo={`${p.nome} (${partyState({ partido: mandate?.partido ?? null, uf: mandate?.uf ?? null })})`}
        descricao={previewDescription(preview)}
        imagem={previewImage("deputados", p.id, preview, { legislatura: p.legislatura })}
        feed={{ caminho: `/feeds/deputados/${p.id}.xml`, titulo: `${p.nome}: votos e proposições` }}
      />

      <PageBar
        voltar={{ href: "/deputados", texto: "Deputados" }}
        acoes={
          <>
            <FollowButton tipo="DEPUTADO" alvo={p.id} seguindo={following} principal descricao={`Receber por e-mail os votos e as proposições de ${p.nome}.`} />
            <Link to={`/deputados/comparar?ids=${p.id}`} className="botao">
              <IconCompare /> Comparar
            </Link>
            <ReportLink recortes={[`deputado:${p.id}`, `gastos-deputado:${p.id}`]} />
            <ActionsMenu>
              <FeedLink caminho={`/feeds/deputados/${p.id}.xml`} descricao={`Os votos e as proposições mais recentes de ${p.nome}.`} className="item-menu" />
              <CopyText texto="Copiar link do perfil" className="item-menu" />
              <a href={`https://www.camara.leg.br/deputados/${p.id}`} target="_blank" rel="noreferrer" className="item-menu">
                <IconExternal /> Página na Câmara
              </a>
            </ActionsMenu>
          </>
        }
      />

      {/* 3:6:9 grid: identification 9 + mandate 3; metrics 6 + 3 + 3 and 3 + 3 + 6, mirrored. */}
      <div className="grade-12 mb-6">
        <div className="cartao s9 flex flex-col gap-6 p-3 sm:flex-row sm:items-center sm:p-6">
          <Avatar nome={p.nome} urlFoto={p.urlFoto} tamanho="g" />
          <div className="flex min-w-0 flex-col gap-1.5">
            <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl">{p.nome}</h1>
            <div className="flex flex-wrap items-center gap-2 text-sm">
              {mandate && (
                <span className="font-medium">
                  {mandate.partido ?? "Sem partido"} · {mandate.uf}
                </span>
              )}
              {mandate?.situacao && <Badge tom={mandate.situacao === "Exercício" ? "destaque" : "neutro"}>{mandate.situacao}</Badge>}
              {mandate?.condicao && <Badge>{mandate.condicao}</Badge>}
              {p.falecimento && <Badge>Falecido em {data(p.falecimento)}</Badge>}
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
              {p.website && <ExternalLink href={p.website}>Site</ExternalLink>}
              {p.redesSociais.map((r) => (
                <ExternalLink key={r} href={r}>
                  {networkName(r)}
                </ExternalLink>
              ))}
            </div>
          </div>
        </div>

        {/* Below xl, the full row: in half a row there would be an empty gap beside it. */}
        <div className="cartao col-span-12 flex flex-col gap-3 p-3 sm:p-6 xl:col-span-3">
          <span className="rotulo text-[11px]">Legislatura</span>
          {terms.length > 1 ? (
            <QuickFilter
              nome="legislatura"
              rotulo="Legislatura"
              rotuloVisivel={false}
              action={pathname}
              valor={String(p.legislatura)}
              opcoes={terms.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
            />
          ) : (
            <span className="text-sm font-medium">{p.legislatura}ª legislatura</span>
          )}
          <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
            <div className="flex flex-wrap justify-between gap-x-3">
              <dt className="suave">Na Câmara desde</dt>
              <dd className="font-medium tabular-nums">{p.legislaturaInicial ?? p.legislatura}ª legislatura</dd>
            </div>
            {updatedAt && (
              <div className="flex flex-wrap justify-between gap-x-3">
                <dt className="suave">Dados até</dt>
                <dd className="font-medium tabular-nums">{data(updatedAt)}</dd>
              </div>
            )}
          </dl>
        </div>

        <section aria-label="Métricas" className="contents">
          <MetricCard
            className="col-span-12 xl:col-span-6"
            rotulo="Gasto da cota"
            valor={compactCurrency(m.gasto)}
            detalhe={`${number(m.lancamentos)} lançamentos na legislatura`}
            {...(dist && dist.gasto.length >= 10 && m.lancamentos > 0
              ? {
                  grafico: (
                    <DistributionCurve
                      ordenados={dist.gasto}
                      valor={m.gasto}
                      formatar={compactCurrency}
                      formatarEixo={(v) => `${number(Math.round(v / 1000))} mil`}
                      unidade="deputados com gasto na legislatura"
                      comparacaoExtra={party?.gasto != null ? `Mediana do ${partyAcronym}: ${compactCurrency(party.gasto)}.` : undefined}
                    />
                  ),
                }
              : comparison(m.gasto, chamber.gasto, party?.gasto, "quantidade", compactCurrency, dist?.gasto))}
            metrica="gasto"
            periodo={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            rotulo="Presença em votações"
            valor={<IndicatorValue indicador={m.presencaVotacoes} />}
            detalhe={indicatorBase(m.presencaVotacoes)}
            {...comparison(m.presencaVotacoes.percentual, chamber.presencaVotacoes, party?.presencaVotacoes, "percentual", (v) => percentage(v), dist?.presencaVotacoes, m.presencaVotacoes.total)}
            metrica="presencaVotacoes"
            periodo={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            rotulo="Fidelidade partidária"
            valor={<IndicatorValue indicador={m.fidelidadePartidaria} />}
            detalhe={indicatorBase(m.fidelidadePartidaria)}
            {...comparison(m.fidelidadePartidaria.percentual, chamber.fidelidadePartidaria, party?.fidelidadePartidaria, "percentual", (v) => percentage(v), dist?.fidelidadePartidaria, m.fidelidadePartidaria.total)}
            metrica="fidelidadePartidaria"
            periodo={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            rotulo="Alinhamento com o governo"
            valor={<IndicatorValue indicador={m.alinhamentoGoverno} />}
            detalhe={indicatorBase(m.alinhamentoGoverno)}
            {...comparison(m.alinhamentoGoverno.percentual, chamber.alinhamentoGoverno, party?.alinhamentoGoverno, "percentual", (v) => percentage(v), dist?.alinhamentoGoverno, m.alinhamentoGoverno.total)}
            metrica="alinhamentoGoverno"
            periodo={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            rotulo="Presença em reuniões"
            valor={<IndicatorValue indicador={m.presencaReunioes} />}
            detalhe={indicatorBase(m.presencaReunioes)}
            {...comparison(m.presencaReunioes.percentual, chamber.presencaReunioes, party?.presencaReunioes, "percentual", (v) => percentage(v), dist?.presencaReunioes, m.presencaReunioes.total)}
            metrica="presencaReunioes"
            periodo={period}
          />
          <MetricCard
            className="col-span-12 xl:col-span-6"
            rotulo="Proposições apresentadas"
            valor={number(m.proposicoesApresentadas)}
            detalhe={`${number(m.proposicoesTransformadas)} viraram lei${lawRate != null ? ` (${percentage(lawRate)})` : ""}`}
            {...comparison(m.proposicoesApresentadas, chamber.proposicoesApresentadas, party?.proposicoesApresentadas, "quantidade", number, dist?.proposicoesApresentadas)}
            metrica="proposicoesApresentadas"
            periodo={period}
          />
        </section>
      </div>

      <Tabs
        abas={[
          { href: base + suffix, titulo: "Gastos", icone: IconSpending, ativa: pathname === base },
          { href: `${base}/votacoes${suffix}`, titulo: "Votações", icone: IconVotingEvents, ativa: pathname.endsWith("/votacoes") },
          { href: `${base}/proposicoes${suffix}`, titulo: "Proposições", icone: IconProposals, ativa: pathname.endsWith("/proposicoes") },
          { href: `${base}/atuacao${suffix}`, titulo: "Atuação", icone: IconActivity, ativa: pathname.endsWith("/atuacao") },
          { href: `${base}/trajetoria${suffix}`, titulo: "Trajetória", icone: IconTrajectory, ativa: pathname.endsWith("/trajetoria") },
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
        <Suspense fallback={<Skeleton className="h-24" />}>
          <Await resolve={similarItems} errorElement={<p className="suave text-sm">Não foi possível calcular agora.</p>}>
            {(items) =>
              items.length === 0 ? (
                <p className="suave text-sm">Sem votações suficientes em comum para comparar.</p>
              ) : (
                <ul className="grid gap-3 sm:grid-cols-2">
                  {items.map((s) => (
                    <li key={s.deputado.id} className="flex items-center gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700">
                      <div className="min-w-0 flex-1">
                        <Link to={`/deputados/${s.deputado.id}`} className="link block truncate">
                          {deputyName(s.deputado)}
                        </Link>
                        <span className="suave text-xs">
                          {partyState(s.deputado) || "—"} · {number(s.votacoesEmComum)} votações em comum
                        </span>
                      </div>
                      <div className="text-right">
                        <div className="font-semibold tabular-nums">
                          {s.concordancia == null ? <span className="suave text-sm font-normal">sem dados</span> : percentage(s.concordancia)}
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

function ExternalLink({ href, children }: { href: string; children: React.ReactNode }) {
  const url = /^https?:\/\//.test(href) ? href : `https://${href}`;
  return (
    <a href={url} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
      {children} <IconExternal className="size-3" />
    </a>
  );
}

function networkName(url: string) {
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
