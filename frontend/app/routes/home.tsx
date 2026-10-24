import { Suspense } from "react";
import { Await, Form, Link } from "react-router";
import type { Route } from "./+types/home";
import { BuscaGlobal } from "~/components/busca-global";
import { Selecao } from "~/components/controles";
import { IconeSeta } from "~/components/icones";
import { CartaoMetrica, Esqueleto, Selo, SeloResultado } from "~/components/ui";
import { MiniPlacar } from "~/components/votacao";
import { situacaoCurta, tituloVotacao } from "~/lib/votacao";
import { listarDeputados } from "~/server/deputados.server";
import { buscarPanoramaGastos } from "~/server/gastos.server";
import { listarProposicoes } from "~/server/proposicoes.server";
import { anoMaisRecente } from "~/server/referencias.server";
import { listarVotacoes } from "~/server/votacoes.server";
import { data, dataHora, moedaCompacta, moedaInteira, numero } from "~/lib/formato";
import { useReferencias } from "~/lib/use-referencias";
import { MetaPagina } from "~/components/compartilhamento";

export async function loader({ request }: Route.LoaderArgs) {
  // O que não depende do ano sai antes de esperar por ele. As listas da parte de baixo chegam depois
  // (streaming), com esqueleto enquanto carregam.
  const votacoesRecentes = listarVotacoes(request, { nominal: true, itens: 1 });
  // Lista da home: só o Plenário (as comissões votam muitos requerimentos de procedimento).
  const votacoesPlenario = listarVotacoes(request, { nominal: true, orgao: "PLEN", itens: 4 });
  votacoesPlenario.catch(() => {});
  const andaram = listarProposicoes(request, { ordenarPor: "ultimaTramitacao", itens: 5 });
  const emExercicio = listarDeputados(request, { emExercicio: true, itens: 1 });
  // Evita "unhandled rejection" enquanto ainda não foram aguardadas; o erro aparece no <Await> ou no await abaixo.
  votacoesRecentes.catch(() => {});
  andaram.catch(() => {});
  emExercicio.catch(() => {});

  const [anoGastos, anoProposicoes] = await Promise.all([anoMaisRecente("despesas"), anoMaisRecente("proposicoes")]);
  const [gastos, proposicoes, deputados] = await Promise.all([
    buscarPanoramaGastos(request, { ano: anoGastos }),
    listarProposicoes(request, { apresentacaoInicio: `${anoProposicoes}-01-01`, itens: 1 }),
    emExercicio,
  ]);

  return {
    anoGastos,
    anoProposicoes,
    gastos,
    proposicoesNoAno: proposicoes.total,
    emExercicio: deputados.total,
    votacoesRecentes,
    votacoesPlenario,
    andaram,
  };
}

export default function Home({ loaderData }: Route.ComponentProps) {
  const { gastos, anoGastos, anoProposicoes } = loaderData;
  const { ufs } = useReferencias();
  const ultimoMes = gastos.serieMensal.at(-1)?.mes;

  return (
    <>
      <MetaPagina
        titulo="NexoPúblico — dados abertos da Câmara dos Deputados"
        semSufixo
        descricao="Despesas da cota parlamentar, votações, proposições e tramitações da Câmara dos Deputados, com a regra de cálculo e a fonte de cada métrica."
      />

      <section className="mx-auto max-w-3xl pt-4 pb-10 text-center sm:pt-10">
        {/* Logo completo; no escuro, a versão com o "Nexo" e o slogan em verde-claro. */}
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
          <BuscaGlobal grande />
        </div>
        <Form action="/deputados" method="get" className="mt-4 flex flex-wrap items-center justify-center gap-2 text-sm">
          <Selecao
            nome="uf"
            rotulo="Deputados por UF:"
            disposicao="linha"
            todos="Escolha a UF"
            obrigatorio
            valor=""
            // Com JavaScript, escolher já leva à lista; o botão fica para quem navega sem.
            aoMudar={(uf, form) => uf && form?.requestSubmit()}
            opcoes={ufs.map((u) => ({ valor: u.id, texto: u.nome }))}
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
          <CartaoMetrica
            rotulo={`Gasto da cota em ${anoGastos}`}
            valor={moedaCompacta(gastos.total)}
            detalhe={`${moedaInteira(gastos.total)}${ultimoMes && ultimoMes < 12 ? ` · até ${String(ultimoMes).padStart(2, "0")}/${anoGastos}` : ""}`}
            comparacoes={[{ rotulo: "Média por deputado", valor: moedaCompacta(gastos.mediaPorDeputado) }]}
            metrica="gasto"
            periodo={String(anoGastos)}
          />
          <Suspense fallback={<CartaoCarregando rotulo="Votações nominais" />}>
            <Await resolve={loaderData.votacoesRecentes} errorElement={<CartaoCarregando rotulo="Votações nominais" erro />}>
              {(v) => (
                <CartaoMetrica
                  rotulo="Votações nominais"
                  valor={numero(v.total)}
                  detalhe="nos últimos 90 dias, em todos os órgãos"
                />
              )}
            </Await>
          </Suspense>
          <CartaoMetrica
            rotulo={`Proposições em ${anoProposicoes}`}
            valor={numero(loaderData.proposicoesNoAno)}
            detalhe="PL, PLP, PEC, MPV e PDL apresentados"
            metrica="proposicoesApresentadas"
          />
          <CartaoMetrica rotulo="Deputados em exercício" valor={numero(loaderData.emExercicio)} detalhe="de 513 cadeiras" />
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
          <Suspense fallback={<ListaCarregando />}>
            <Await resolve={loaderData.votacoesPlenario} errorElement={<p className="suave text-sm">Não foi possível carregar.</p>}>
              {(v) =>
                v.itens.length === 0 ? (
                  <p className="suave text-sm">Nenhuma votação nominal no Plenário nos últimos 90 dias.</p>
                ) : (
                  <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                    {v.itens.map((x) => {
                      const nome = tituloVotacao(x.proposicao);
                      return (
                        <li key={x.id} className="flex flex-col gap-1.5 py-3">
                          <div className="flex flex-wrap items-baseline gap-x-2 gap-y-1 text-sm">
                            <Link to={`/votacoes/${x.id}`} className="font-semibold hover:underline">
                              {nome.principal ?? "Votação"}
                            </Link>
                            {nome.detalhe && <span className="suave">{nome.detalhe}</span>}
                            <span className="ml-auto">
                              <SeloResultado resultado={x.resultado} />
                            </span>
                          </div>
                          {x.placar && <MiniPlacar sim={x.placar.sim ?? 0} nao={x.placar.nao ?? 0} outros={x.placar.outros ?? 0} />}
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
          <Suspense fallback={<ListaCarregando />}>
            <Await resolve={loaderData.andaram} errorElement={<p className="suave text-sm">Não foi possível carregar.</p>}>
              {(p) => (
                <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                  {p.itens.map((x) => (
                    <li key={x.id} className="flex flex-col gap-1.5 py-3">
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <Link to={`/proposicoes/${x.id}`} className="font-semibold hover:underline">
                          {x.titulo}
                        </Link>
                        {situacaoCurta(x.situacao) && <Selo tom="destaque">{situacaoCurta(x.situacao)}</Selo>}
                        {x.orgaoAtual && <Selo>{x.orgaoAtual}</Selo>}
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
          Metodologia e fontes <IconeSeta />
        </span>
      </Link>
    </>
  );
}

function CartaoCarregando({ rotulo, erro = false }: { rotulo: string; erro?: boolean }) {
  return (
    <div className="cartao p-4">
      <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{rotulo}</span>
      {erro ? <p className="suave mt-2 text-sm">Indisponível agora.</p> : <Esqueleto className="mt-2 h-8 w-24" />}
    </div>
  );
}

function ListaCarregando() {
  return (
    <div className="space-y-4 py-2" aria-label="Carregando">
      {[0, 1, 2].map((i) => (
        <div key={i}>
          <Esqueleto className="mb-2 h-3 w-40" />
          <Esqueleto className="h-4 w-full" />
        </div>
      ))}
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
