/**
 * Deputy page frame: profile, headline metrics compared with the Chamber and the party, follow button and tabs.
 *
 * @module ~/routes/deputy/layout
 * @layer presentation
 * @route /deputados/:id
 */
import { Suspense } from "react";
import { Await, Link, Outlet, useLocation, useRouteLoaderData, useSearchParams, type ShouldRevalidateFunctionArgs } from "react-router";
import type { loader as rootLoader } from "~/root";
import type { Route } from "./+types/layout";
import { Avatar } from "~/components/deputy";
import { IconActivity, IconCompare, IconExternal, IconSpending, IconProposals, IconTrajectory, IconVotingEvents } from "~/components/icons";
import { QuickFilter } from "~/components/filters";
import { Tabs, PageBar, MetricCard, CopyText, Skeleton, ActionsMenu, Badge, IndicatorValue, indicatorBase } from "~/components/ui";
import { FollowButton } from "~/components/account";
import { isFollowing } from "~/lib/account.server";
import { fetchDeputy, fetchDistribution, fetchSimilar } from "~/server/deputies.server";
import { MetricComparison, DistributionCurve } from "~/components/comparison";
import { references } from "~/server/references.server";
import { data, compactCurrency, deputyName, number, partyState, percentage } from "~/lib/format";
import { ifChanged } from "~/lib/revalidation";
import { routeId, integer } from "~/lib/url";
import { previewImage, FeedLink, PageMeta } from "~/components/sharing";
import { previewDescription, deputyPreview } from "~/lib/sharing";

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

  return { profile, similar: similarItems, terms, following, distribution };
}

export function shouldRevalidate(args: ShouldRevalidateFunctionArgs) {
  return ifChanged(args, ["legislatura"]);
}

export default function Deputy({ loaderData }: Route.ComponentProps) {
  const { profile: p, similar: similarItems, terms, following, distribution: dist } = loaderData;
  const m = p.metricas;
  const chamber = p.comparacao.camara;
  const party = p.comparacao.partido;
  const mandate = p.mandatoAtual;
  const partyAcronym = mandate?.partido ?? "partido";
  const period = `${p.legislatura}ª legislatura`;
  const preview = deputyPreview(p);
  const { pathname } = useLocation();
  const updatedAt = useRouteLoaderData<typeof rootLoader>("root")?.updatedAt;
  const [search] = useSearchParams();
  const suffix = search.get("legislatura") ? `?legislatura=${search.get("legislatura")}` : "";
  const base = `/deputados/${p.id}`;
  const lawRate = m.proposicoesApresentadas > 0 ? (m.proposicoesTransformadas / m.proposicoesApresentadas) * 100 : null;

  const compare = (chamberValue: string, partyValue: string | null) => [
    { label: "Câmara", value: chamberValue },
    ...(partyValue != null ? [{ label: partyAcronym, value: partyValue }] : []),
  ];

  // Comparison of one metric: bars with the value and the position among deputies. With a small base (the value
  // already comes dimmed) or no value, only the medians as text.
  const comparison = (
    value: number | null,
    chamberM: number | null,
    partyM: number | null | undefined,
    scale: "percentage" | "count",
    format: (v: number) => string,
    distribution: number[] | undefined,
    total = 99,
  ) =>
    value != null && total >= 20
      ? {
          chart: (
            <MetricComparison
              value={value}
              chamberMedian={chamberM}
              partyMedian={partyM ?? null}
              partyAcronym={partyAcronym}
              scale={scale}
              format={format}
              distribution={distribution}
              sex={p.sexo}
            />
          ),
        }
      : { comparisons: compare(chamberM != null ? format(chamberM) : "—", partyM != null ? format(partyM) : null), comparisonsTitle: "Medianas" };

  return (
    <>
      <PageMeta
        title={`${p.nome} (${partyState({ partido: mandate?.partido ?? null, uf: mandate?.uf ?? null })})`}
        description={previewDescription(preview)}
        image={previewImage("deputados", p.id, preview, { legislatura: p.legislatura })}
        feed={{ path: `/feeds/deputados/${p.id}.xml`, title: `${p.nome}: votos e proposições` }}
      />

      <PageBar
        goBack={{ href: "/deputados", text: "Deputados" }}
        actions={
          <>
            <FollowButton
              kind="DEPUTADO"
              target={p.id}
              following={following}
              principal
              description={`Acompanhar em Itens seguidos os votos e as proposições de ${p.nome}.`}
            />
            <Link to={`/deputados/comparar?ids=${p.id}`} className="btn">
              <IconCompare /> Comparar
            </Link>
            <ActionsMenu>
              <FeedLink
                path={`/feeds/deputados/${p.id}.xml`}
                description={`Os votos e as proposições mais recentes de ${p.nome}.`}
                className="menu-item"
              />
              <CopyText text="Copiar link do perfil" className="menu-item" />
              <a href={`https://www.camara.leg.br/deputados/${p.id}`} target="_blank" rel="noreferrer" className="menu-item">
                <IconExternal /> Página na Câmara
              </a>
            </ActionsMenu>
          </>
        }
      />

      {/* 3:6:9 grid: identification 9 + mandate 3; metrics 6 + 3 + 3 and 3 + 3 + 6, mirrored. */}
      <div className="grid-12 mb-6">
        <div className="card s9 flex items-start gap-4 p-3 sm:items-center sm:gap-6 sm:p-6">
          <Avatar name={p.nome} photoUrl={p.urlFoto} size="r" />
          <div className="flex min-w-0 flex-col gap-1.5">
            <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl">{p.nome}</h1>
            <div className="flex flex-wrap items-center gap-2 text-sm">
              {mandate && (
                <span className="font-medium">
                  {mandate.partido ?? "Sem partido"} · {mandate.uf}
                </span>
              )}
              {mandate?.situacao && <Badge tone={mandate.situacao === "Exercício" ? "accent" : "neutral"}>{mandate.situacao}</Badge>}
              {mandate?.condicao && <Badge>{mandate.condicao}</Badge>}
              {p.falecimento && <Badge>Falecido em {data(p.falecimento)}</Badge>}
            </div>
            <p className="muted text-sm">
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
        <div className="card col-span-12 flex flex-col gap-3 p-3 sm:p-6 xl:col-span-3">
          <span className="label text-[11px]">Legislatura</span>
          {terms.length > 1 ? (
            <QuickFilter
              name="legislatura"
              label="Legislatura"
              visibleLabel={false}
              action={pathname}
              value={String(p.legislatura)}
              options={terms.map((l) => ({ value: String(l), text: `${l}ª legislatura` }))}
            />
          ) : (
            <span className="text-sm font-medium">{p.legislatura}ª legislatura</span>
          )}
          <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
            <div className="flex flex-wrap justify-between gap-x-3">
              <dt className="muted">Na Câmara desde</dt>
              <dd className="font-medium tabular-nums">{p.legislaturaInicial ?? p.legislatura}ª legislatura</dd>
            </div>
            {updatedAt && (
              <div className="flex flex-wrap justify-between gap-x-3">
                <dt className="muted">Dados até</dt>
                <dd className="font-medium tabular-nums">{data(updatedAt)}</dd>
              </div>
            )}
          </dl>
        </div>

        <section aria-label="Métricas" className="contents">
          <MetricCard
            className="col-span-12 xl:col-span-6"
            label="Gasto da cota"
            value={compactCurrency(m.gasto)}
            detail={`${number(m.lancamentos)} lançamentos na legislatura`}
            {...(dist && dist.gasto.length >= 10 && m.lancamentos > 0
              ? {
                  chart: (
                    <DistributionCurve
                      sorted={dist.gasto}
                      value={m.gasto}
                      format={compactCurrency}
                      formatAxis={(v) => `${number(Math.round(v / 1000))} mil`}
                      unit="deputados com gasto na legislatura"
                      extraComparison={party?.gasto != null ? `Mediana do ${partyAcronym}: ${compactCurrency(party.gasto)}.` : undefined}
                    />
                  ),
                }
              : comparison(m.gasto, chamber.gasto, party?.gasto, "count", compactCurrency, dist?.gasto))}
            metric="gasto"
            period={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            label="Presença em votações"
            value={<IndicatorValue indicator={m.presencaVotacoes} />}
            detail={indicatorBase(m.presencaVotacoes)}
            {...comparison(
              m.presencaVotacoes.percentual,
              chamber.presencaVotacoes,
              party?.presencaVotacoes,
              "percentage",
              (v) => percentage(v),
              dist?.presencaVotacoes,
              m.presencaVotacoes.total,
            )}
            metric="presencaVotacoes"
            period={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            label="Fidelidade partidária"
            value={<IndicatorValue indicator={m.fidelidadePartidaria} />}
            detail={indicatorBase(m.fidelidadePartidaria)}
            {...comparison(
              m.fidelidadePartidaria.percentual,
              chamber.fidelidadePartidaria,
              party?.fidelidadePartidaria,
              "percentage",
              (v) => percentage(v),
              dist?.fidelidadePartidaria,
              m.fidelidadePartidaria.total,
            )}
            metric="fidelidadePartidaria"
            period={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            label="Alinhamento com o governo"
            value={<IndicatorValue indicator={m.alinhamentoGoverno} />}
            detail={indicatorBase(m.alinhamentoGoverno)}
            {...comparison(
              m.alinhamentoGoverno.percentual,
              chamber.alinhamentoGoverno,
              party?.alinhamentoGoverno,
              "percentage",
              (v) => percentage(v),
              dist?.alinhamentoGoverno,
              m.alinhamentoGoverno.total,
            )}
            metric="alinhamentoGoverno"
            period={period}
          />
          <MetricCard
            className="col-span-6 xl:col-span-3"
            label="Presença em reuniões"
            value={<IndicatorValue indicator={m.presencaReunioes} />}
            detail={indicatorBase(m.presencaReunioes)}
            {...comparison(
              m.presencaReunioes.percentual,
              chamber.presencaReunioes,
              party?.presencaReunioes,
              "percentage",
              (v) => percentage(v),
              dist?.presencaReunioes,
              m.presencaReunioes.total,
            )}
            metric="presencaReunioes"
            period={period}
          />
          <MetricCard
            className="col-span-12 xl:col-span-6"
            label="Proposições apresentadas"
            value={number(m.proposicoesApresentadas)}
            detail={`${number(m.proposicoesTransformadas)} viraram lei${lawRate != null ? ` (${percentage(lawRate)})` : ""}`}
            {...comparison(
              m.proposicoesApresentadas,
              chamber.proposicoesApresentadas,
              party?.proposicoesApresentadas,
              "count",
              number,
              dist?.proposicoesApresentadas,
            )}
            metric="proposicoesApresentadas"
            period={period}
          />
        </section>
      </div>

      <Tabs
        tabs={[
          { href: base + suffix, title: "Gastos", icon: IconSpending, active: pathname === base },
          { href: `${base}/votacoes${suffix}`, title: "Votações", icon: IconVotingEvents, active: pathname.endsWith("/votacoes") },
          { href: `${base}/proposicoes${suffix}`, title: "Proposições", icon: IconProposals, active: pathname.endsWith("/proposicoes") },
          { href: `${base}/atuacao${suffix}`, title: "Atuação", icon: IconActivity, active: pathname.endsWith("/atuacao") },
          { href: `${base}/trajetoria${suffix}`, title: "Trajetória", icon: IconTrajectory, active: pathname.endsWith("/trajetoria") },
        ]}
      />
      <div className="pt-6">
        <Outlet />
      </div>

      <section className="card mt-6 p-3 sm:p-6" aria-labelledby="semelhantes">
        <h2 id="semelhantes" className="font-semibold">
          Deputados que mais votam parecido
        </h2>
        <p className="muted mb-4 text-sm">Concordância nas votações nominais do Plenário em que os dois votaram Sim ou Não.</p>
        <Suspense fallback={<Skeleton className="h-24" />}>
          <Await resolve={similarItems} errorElement={<p className="muted text-sm">Não foi possível calcular agora.</p>}>
            {(items) =>
              items.length === 0 ? (
                <p className="muted text-sm">Sem votações suficientes em comum para comparar.</p>
              ) : (
                <ul className="grid gap-3 sm:grid-cols-2">
                  {items.map((s) => (
                    <li key={s.deputado.id} className="flex items-center gap-3 rounded-lg border border-slate-200 p-3 dark:border-slate-700">
                      <div className="min-w-0 flex-1">
                        <Link to={`/deputados/${s.deputado.id}`} className="link block truncate">
                          {deputyName(s.deputado)}
                        </Link>
                        <span className="muted text-xs">
                          {partyState(s.deputado) || "—"} · {number(s.votacoesEmComum)} votações em comum
                        </span>
                      </div>
                      <div className="text-right">
                        <div className="font-semibold tabular-nums">
                          {s.concordancia == null ? <span className="muted text-sm font-normal">sem dados</span> : percentage(s.concordancia)}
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

interface ExternalLinkProps {
  href: string;
  children: React.ReactNode;
}

function ExternalLink({ href, children }: ExternalLinkProps) {
  const url = /^https?:\/\//.test(href) ? href : `https://${href}`;

  return (
    <a href={url} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
      {children} <IconExternal className="size-3" />
    </a>
  );
}

function networkName(url: string) {
  const host = url
    .replace(/^https?:\/\/(www\.)?/, "")
    .split("/")[0]
    .toLowerCase();
  if (host.includes("instagram")) return "Instagram";
  if (host.includes("facebook")) return "Facebook";
  if (host.includes("twitter") || host === "x.com") return "X (Twitter)";
  if (host.includes("youtube") || host.includes("youtu.be")) return "YouTube";
  if (host.includes("tiktok")) return "TikTok";
  if (host.includes("linkedin")) return "LinkedIn";
  return host;
}

export { ErrorBoundary } from "~/lib/route";
