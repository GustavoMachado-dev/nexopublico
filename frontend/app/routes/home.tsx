import { Suspense } from "react";
import { Await, Form, Link } from "react-router";
import type { Route } from "./+types/home";
import { GlobalSearch } from "~/components/busca-global";
import { Selection } from "~/components/controles";
import { IconArrow } from "~/components/icones";
import { MetricCard, Skeleton, Badge, ResultBadge } from "~/components/ui";
import { MiniScoreboard } from "~/components/votacao";
import { shortStatus, votingTitle } from "~/lib/votacao";
import { listDeputies } from "~/server/deputados.server";
import { fetchSpendingOverview } from "~/server/gastos.server";
import { listProposals } from "~/server/proposicoes.server";
import { latestYear } from "~/server/referencias.server";
import { listVotingEvents } from "~/server/votacoes.server";
import { data, compactCurrency, wholeCurrency, number } from "~/lib/formato";
import { useReferences } from "~/lib/use-referencias";
import { PageMeta } from "~/components/compartilhamento";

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
    anoGastos: spendingYear,
    anoProposicoes: proposalsYear,
    gastos: spending,
    proposicoesNoAno: proposals.total,
    emExercicio: deputies.total,
    votacoesRecentes: recentVotingEvents,
    votacoesPlenario: plenaryVotingEvents,
    andaram: moved,
  };
}

export default function Home({ loaderData }: Route.ComponentProps) {
  const { gastos: spending, anoGastos: spendingYear, anoProposicoes: proposalsYear } = loaderData;
  const { ufs: states } = useReferences();
  const lastMonth = spending.serieMensal.at(-1)?.mes;

  return (
    <>
      <PageMeta
        titulo="NexoPúblico — dados abertos da Câmara dos Deputados"
        semSufixo
        descricao="Despesas da cota parlamentar, votações, proposições e tramitações da Câmara dos Deputados, com a regra de cálculo e a fonte de cada métrica."
      />

      <section className="mx-auto max-w-3xl pt-4 pb-10 text-center sm:pt-10">
        {/* Full logo; in dark mode, the version with "Nexo" and the tagline in light green. */}
        <img src="/marca/logo.webp" alt="NexoPúblico: gastos públicos mais transparentes" width={720} height={166} className="mx-auto mb-9 h-auto w-full max-w-md dark:hidden" />
        <img src="/marca/logo-escuro.webp" alt="NexoPúblico: gastos públicos mais transparentes" width={720} height={166} className="mx-auto mb-9 hidden h-auto w-full max-w-md dark:block" />
        <h1 className="text-3xl font-semibold tracking-tight text-balance sm:text-5xl">
          Dados abertos da Câmara dos Deputados
        </h1>
        <p className="suave mx-auto mt-4 max-w-2xl text-lg text-pretty">
          Despesas da cota parlamentar, votações nominais, proposições e tramitações, carregadas dos arquivos
          públicos da Câmara. Cada métrica informa a regra de cálculo, as ressalvas e a fonte.
        </p>
        <div className="mx-auto mt-9 max-w-2xl text-left">
          <GlobalSearch grande />
        </div>
        <Form action="/deputados" method="get" className="mt-4 flex flex-wrap items-center justify-center gap-2 text-sm">
          <Selection
            nome="uf"
            rotulo="Deputados por UF:"
            disposicao="linha"
            todos="Escolha a UF"
            obrigatorio
            valor=""
            // With JavaScript, choosing goes straight to the list; the button stays for those browsing without it.
            aoMudar={(stateCode, form) => stateCode && form?.requestSubmit()}
            opcoes={states.map((u) => ({ valor: u.id, texto: u.nome }))}
          />
          <input type="hidden" name="emExercicio" value="true" />
          <button type="submit" className="botao-primario py-1.5">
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
            rotulo={`Gasto da cota em ${spendingYear}`}
            valor={compactCurrency(spending.total)}
            detalhe={`${wholeCurrency(spending.total)}${lastMonth && lastMonth < 12 ? ` · até ${String(lastMonth).padStart(2, "0")}/${spendingYear}` : ""}`}
            comparacoes={[{ rotulo: "Média por deputado", valor: compactCurrency(spending.mediaPorDeputado) }]}
            metrica="gasto"
            periodo={String(spendingYear)}
          />
          <Suspense fallback={<LoadingCard rotulo="Votações nominais" />}>
            <Await resolve={loaderData.votacoesRecentes} errorElement={<LoadingCard rotulo="Votações nominais" erro />}>
              {(v) => (
                <MetricCard
                  rotulo="Votações nominais"
                  valor={number(v.total)}
                  detalhe="nos últimos 90 dias, em todos os órgãos"
                />
              )}
            </Await>
          </Suspense>
          <MetricCard
            rotulo={`Proposições em ${proposalsYear}`}
            valor={number(loaderData.proposicoesNoAno)}
            detalhe="PL, PLP, PEC, MPV e PDL apresentados"
            metrica="proposicoesApresentadas"
          />
          <MetricCard rotulo="Deputados em exercício" valor={number(loaderData.emExercicio)} detalhe="de 513 cadeiras" />
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="cartao p-3 sm:p-6">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="font-semibold">Votações em Plenário</h2>
            <Link to="/votacoes?orgao=PLEN&nominal=true" className="link text-sm">
              Todas
            </Link>
          </div>
          <Suspense fallback={<LoadingList />}>
            <Await resolve={loaderData.votacoesPlenario} errorElement={<p className="suave text-sm">Não foi possível carregar.</p>}>
              {(v) =>
                v.itens.length === 0 ? (
                  <p className="suave text-sm">Nenhuma votação nominal no Plenário nos últimos 90 dias.</p>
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
                            {name.detalhe && <span className="suave">{name.detalhe}</span>}
                            <span className="ml-auto">
                              <ResultBadge resultado={x.resultado} />
                            </span>
                          </div>
                          {x.placar && <MiniScoreboard sim={x.placar.sim ?? 0} nao={x.placar.nao ?? 0} outros={x.placar.outros ?? 0} />}
                          <span className="suave text-xs tabular-nums">{data(x.data)}</span>
                        </li>
                      );
                    })}
                  </ul>
                )
              }
            </Await>
          </Suspense>
        </section>

        <section className="cartao p-3 sm:p-6">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="font-semibold">Proposições com tramitação recente</h2>
            <Link to="/proposicoes?ordenarPor=ultimaTramitacao" className="link text-sm">
              Todas
            </Link>
          </div>
          <Suspense fallback={<LoadingList />}>
            <Await resolve={loaderData.andaram} errorElement={<p className="suave text-sm">Não foi possível carregar.</p>}>
              {(p) => (
                <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                  {p.itens.map((x) => (
                    <li key={x.id} className="flex flex-col gap-1.5 py-3">
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <Link to={`/proposicoes/${x.id}`} className="font-semibold hover:underline">
                          {x.titulo}
                        </Link>
                        {shortStatus(x.situacao) && <Badge tom="destaque">{shortStatus(x.situacao)}</Badge>}
                        {x.orgaoAtual && <Badge>{x.orgaoAtual}</Badge>}
                        <span className="suave ml-auto text-xs tabular-nums">{data(x.ultimaTramitacao)}</span>
                      </div>
                      <p className="suave line-clamp-2 text-sm">{x.ementa}</p>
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
        className="group mt-9 flex items-center justify-between gap-4 rounded-xl border border-dashed border-destaque-300 bg-destaque-50/60 px-5 py-4 text-sm dark:border-destaque-800 dark:bg-destaque-950/40"
      >
        <span>
          <span className="font-semibold">Projeto independente, sem vínculo com a Câmara dos Deputados.</span>{" "}
          <span className="suave">
            Fontes, frequência de atualização, regras de cálculo e limitações dos dados. Código-fonte aberto.
          </span>
        </span>
        <span className="inline-flex shrink-0 items-center gap-1 font-medium text-destaque-700 group-hover:underline dark:text-destaque-300">
          Metodologia e fontes <IconArrow />
        </span>
      </Link>
    </>
  );
}

function LoadingCard({ rotulo: label, erro: error = false }: { rotulo: string; erro?: boolean }) {
  return (
    <div className="cartao p-4">
      <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{label}</span>
      {error ? <p className="suave mt-2 text-sm">Indisponível agora.</p> : <Skeleton className="mt-2 h-8 w-24" />}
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

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
