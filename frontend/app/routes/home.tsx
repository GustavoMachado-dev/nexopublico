/**
 * Home page: global search, the latest numbers and shortcuts to the main sections.
 *
 * @module ~/routes/home
 * @layer presentation
 * @route /
 */
import { Suspense } from "react";
import { Await, Form, Link } from "react-router";
import type { Route } from "./+types/home";
import { GlobalSearch } from "~/components/global-search";
import { SingleSelect, useNative } from "~/components/controls";
import { IconArrow } from "~/components/icons";
import { MetricCard, Skeleton, Badge, ResultBadge } from "~/components/ui";
import { MiniScoreboard } from "~/components/voting";
import { shortStatus, votingTitle } from "~/lib/voting";
import { listDeputies } from "~/server/deputies.server";
import { fetchSpendingOverview } from "~/server/spending.server";
import { listProposals } from "~/server/proposals.server";
import { latestYear } from "~/server/references.server";
import { listVotingEvents } from "~/server/voting.server";
import { data, compactCurrency, wholeCurrency, number } from "~/lib/format";
import { useReferences } from "~/lib/use-references";
import { PageMeta } from "~/components/sharing";

export async function loader({ request }: Route.LoaderArgs) {
  // Whatever does not depend on the year goes out before waiting for it. The lists at the bottom arrive later
  // (streaming), with a skeleton while they load.
  const recentVotingEvents = listVotingEvents(request, { nominal: true, itens: 1 });
  // Home list: Plenary only (committees vote on many procedural motions).
  const plenaryVotingEvents = listVotingEvents(request, { nominal: true, orgao: "PLEN", itens: 4 });
  plenaryVotingEvents.catch(() => {});
  const moved = listProposals(request, { ordenarPor: "ultimaTramitacao", itens: 5 });
  const inOffice = listDeputies(request, { emExercicio: true, itens: 1 });
  // Avoids an "unhandled rejection" while they are not yet awaited; the error shows up in <Await> or the await below.
  recentVotingEvents.catch(() => {});
  moved.catch(() => {});
  inOffice.catch(() => {});

  const [spendingYear, proposalsYear] = await Promise.all([latestYear("despesas"), latestYear("proposicoes")]);
  const [spending, proposals, deputies] = await Promise.all([
    fetchSpendingOverview(request, { ano: spendingYear }),
    listProposals(request, { apresentacaoInicio: `${proposalsYear}-01-01`, itens: 1 }),
    inOffice,
  ]);

  return {
    spendingYear,
    proposalsYear,
    spending,
    proposalsInYear: proposals.total,
    inOffice: deputies.total,
    recentVotingEvents,
    plenaryVotingEvents,
    moved,
  };
}

export default function Home({ loaderData }: Route.ComponentProps) {
  const { spending, spendingYear, proposalsYear } = loaderData;
  const { ufs: states } = useReferences();
  const lastMonth = spending.serieMensal.at(-1)?.mes;
  const nativeSelect = useNative();

  return (
    <>
      <PageMeta
        title="NexoPúblico — dados abertos da Câmara dos Deputados"
        withoutSuffix
        description="Despesas da cota parlamentar, votações, proposições e tramitações da Câmara dos Deputados, com a regra de cálculo e a fonte de cada métrica."
      />

      <section className="mx-auto max-w-3xl pt-4 pb-10 text-center sm:pt-10">
        {/* Full logo, from sm up (on a phone the header already shows the brand); in dark mode, the version with "Nexo"
            and the tagline in light green. */}
        <img
          src="/marca/logo.webp"
          alt="NexoPúblico: gastos públicos mais transparentes"
          width={720}
          height={166}
          className="mx-auto mb-9 hidden h-auto w-full max-w-md sm:block sm:dark:hidden"
        />
        <img
          src="/marca/logo-escuro.webp"
          alt="NexoPúblico: gastos públicos mais transparentes"
          width={720}
          height={166}
          className="mx-auto mb-9 hidden h-auto w-full max-w-md sm:dark:block"
        />
        <h1 className="text-3xl font-semibold tracking-tight text-balance sm:text-5xl">Dados abertos da Câmara dos Deputados</h1>
        <p className="muted mx-auto mt-4 max-w-2xl text-base text-pretty sm:text-lg">
          Despesas da cota parlamentar, votações nominais, proposições e tramitações, carregadas dos arquivos públicos da Câmara. Cada métrica informa
          a regra de cálculo, as ressalvas e a fonte.
        </p>
        <div className="mx-auto mt-6 max-w-2xl text-left sm:mt-9">
          <GlobalSearch large />
        </div>
        <Form action="/deputados" method="get" className="mt-4 flex flex-wrap items-center justify-center gap-2 text-sm">
          <SingleSelect
            name="uf"
            label="Deputados por UF:"
            arrangement="row"
            all="Escolha a UF"
            required
            value=""
            // The custom select goes straight to the list on a choice. The native one (no JavaScript, phone, zoomed
            // window) waits for the button: its arrow keys would navigate on the first state.
            onValueChange={nativeSelect ? undefined : (stateCode, form) => stateCode && form?.requestSubmit()}
            options={states.map((u) => ({ value: u.id, text: u.nome }))}
          />
          <input type="hidden" name="emExercicio" value="true" />
          <button type="submit" className="btn-primary py-1.5">
            Ver deputados
          </button>
        </Form>
      </section>

      <section aria-labelledby="numeros" className="mb-10">
        <h2 id="numeros" className="sr-only">
          A Câmara em números
        </h2>
        <div className="grid gap-6 sm:grid-cols-2 xl:grid-cols-4">
          <MetricCard
            label={`Gasto da cota em ${spendingYear}`}
            value={compactCurrency(spending.total)}
            detail={`${wholeCurrency(spending.total)}${lastMonth && lastMonth < 12 ? ` · até ${String(lastMonth).padStart(2, "0")}/${spendingYear}` : ""}`}
            comparisons={[{ label: "Média por deputado", value: compactCurrency(spending.mediaPorDeputado) }]}
            metric="gasto"
            period={String(spendingYear)}
          />
          <Suspense fallback={<LoadingCard label="Votações nominais" />}>
            <Await resolve={loaderData.recentVotingEvents} errorElement={<LoadingCard label="Votações nominais" error />}>
              {(v) => <MetricCard label="Votações nominais" value={number(v.total)} detail="nos últimos 90 dias, em todos os órgãos" />}
            </Await>
          </Suspense>
          <MetricCard
            label={`Proposições em ${proposalsYear}`}
            value={number(loaderData.proposalsInYear)}
            detail="PL, PLP, PEC, MPV e PDL apresentados"
            metric="proposicoesApresentadas"
          />
          <MetricCard label="Deputados em exercício" value={number(loaderData.inOffice)} detail="de 513 cadeiras" />
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="card p-3 sm:p-6">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="font-semibold">Votações em Plenário</h2>
            <Link to="/votacoes?orgao=PLEN&nominal=true" className="link text-sm">
              Todas
            </Link>
          </div>
          <Suspense fallback={<LoadingList />}>
            <Await resolve={loaderData.plenaryVotingEvents} errorElement={<p className="muted text-sm">Não foi possível carregar.</p>}>
              {(v) =>
                v.itens.length === 0 ? (
                  <p className="muted text-sm">Nenhuma votação nominal no Plenário nos últimos 90 dias.</p>
                ) : (
                  <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                    {v.itens.map((x) => {
                      const name = votingTitle(x.proposicao);
                      return (
                        <li key={x.id} className="flex flex-col gap-1.5 py-3">
                          <div className="flex flex-wrap items-baseline gap-x-2 gap-y-1 text-sm">
                            <Link to={`/votacoes/${x.id}`} className="font-semibold hover:underline">
                              {name.principal ?? "Votação"}
                            </Link>
                            {name.detail && <span className="muted">{name.detail}</span>}
                            <span className="ml-auto">
                              <ResultBadge result={x.resultado} />
                            </span>
                          </div>
                          {x.placar && <MiniScoreboard yes={x.placar.sim ?? 0} no={x.placar.nao ?? 0} others={x.placar.outros ?? 0} />}
                          <span className="muted text-xs tabular-nums">{data(x.data)}</span>
                        </li>
                      );
                    })}
                  </ul>
                )
              }
            </Await>
          </Suspense>
        </section>

        <section className="card p-3 sm:p-6">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="font-semibold">Proposições com tramitação recente</h2>
            <Link to="/proposicoes?ordenarPor=ultimaTramitacao" className="link text-sm">
              Todas
            </Link>
          </div>
          <Suspense fallback={<LoadingList />}>
            <Await resolve={loaderData.moved} errorElement={<p className="muted text-sm">Não foi possível carregar.</p>}>
              {(p) => (
                <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                  {p.itens.map((x) => (
                    <li key={x.id} className="flex flex-col gap-1.5 py-3">
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <Link to={`/proposicoes/${x.id}`} className="font-semibold hover:underline">
                          {x.titulo}
                        </Link>
                        {shortStatus(x.situacao) && <Badge tone="accent">{shortStatus(x.situacao)}</Badge>}
                        {x.orgaoAtual && <Badge>{x.orgaoAtual}</Badge>}
                        <span className="muted ml-auto text-xs tabular-nums">{data(x.ultimaTramitacao)}</span>
                      </div>
                      <p className="muted line-clamp-2 text-sm">{x.ementa}</p>
                    </li>
                  ))}
                </ul>
              )}
            </Await>
          </Suspense>
        </section>
      </div>

      <Link
        to="/sobre"
        className="group mt-9 flex items-center justify-between gap-4 rounded-xl border border-dashed border-accent-300 bg-accent-50/60 px-5 py-4 text-sm dark:border-accent-800 dark:bg-accent-950/40"
      >
        <span>
          <span className="font-semibold">Projeto independente, sem vínculo com a Câmara dos Deputados.</span>{" "}
          <span className="muted">Fontes, frequência de atualização, regras de cálculo e limitações dos dados. Código-fonte aberto.</span>
        </span>
        <span className="inline-flex shrink-0 items-center gap-1 font-medium text-accent-700 group-hover:underline dark:text-accent-300">
          Metodologia e fontes <IconArrow />
        </span>
      </Link>
    </>
  );
}

interface LoadingCardProps {
  label: string;
  error?: boolean;
}

function LoadingCard({ label, error = false }: LoadingCardProps) {
  return (
    <div className="card p-4">
      <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{label}</span>
      {error ? <p className="muted mt-2 text-sm">Indisponível agora.</p> : <Skeleton className="mt-2 h-8 w-24" />}
    </div>
  );
}

function LoadingList() {
  return (
    <div className="space-y-4 py-2" aria-label="Carregando">
      {[0, 1, 2].map((i) => (
        <div key={i}>
          <Skeleton className="mb-2 h-3 w-40" />
          <Skeleton className="h-4 w-full" />
        </div>
      ))}
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
