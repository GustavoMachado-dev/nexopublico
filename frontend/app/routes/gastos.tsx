import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/gastos";
import { Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, type DefinicaoFiltro, opcoesAnos, opcoesSiglas, rotuloDe } from "~/components/filtros";
import { BarrasHorizontais, ColunasMensais } from "~/components/graficos";
import { DistribuicaoPontos, GraficoPontos, MapaUf } from "~/components/comparacao";
import { CartaoMetrica, CopiarLink, Ressalva, Secao, TituloPagina } from "~/components/ui";
import { buscarPanoramaGastos, listarFornecedores } from "~/server/gastos.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { categoria, cnpjCpf, MESES_COMPLETOS, moeda, moedaCompacta, moedaInteira, nomeDeputado, numero, partidoUf } from "~/lib/formato";
import { useLinkComParametros } from "~/lib/use-parametros";
import { inteiro } from "~/lib/url";
import { useReferencias } from "~/lib/use-referencias";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";
import { Incorporar } from "~/components/incorporar";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  // Com o ano na URL, as consultas saem sem esperar o ano padrão.
  const ano = inteiro(busca.get("ano")) ?? (await anoMaisRecente("despesas"));
  const filtros = {
    ano,
    mes: busca.get("mes"),
    partido: busca.get("partido"),
    uf: busca.get("uf"),
    categoria: busca.get("categoria"),
  };
  const [panorama, fornecedores, anos] = await Promise.all([
    buscarPanoramaGastos(request, filtros),
    listarFornecedores(request, { ano, categoria: filtros.categoria, itens: 10 }),
    anosDisponiveis("despesas"),
  ]);
  return { panorama, fornecedores, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("gastos", args);

export default function Gastos({ loaderData }: Route.ComponentProps) {
  const { panorama: p, fornecedores, anos } = loaderData;
  const refs = useReferencias();
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
  const periodo = p.mes ? `${MESES_COMPLETOS[p.mes - 1]} de ${p.ano}` : String(p.ano);
  const categoriaAtual = inteiro(busca.get("categoria"));

  const opcoesCategoria = refs.categoriasDespesa.map((c) => ({ valor: c.id, texto: categoria(c.nome) }));
  const opcoesUf = refs.ufs.map((u) => ({ valor: u.id, texto: u.nome }));
  const opcoesMes = MESES_COMPLETOS.map((m, i) => ({ valor: String(i + 1), texto: m }));
  const filtros: DefinicaoFiltro[] = [
    { param: "mes", rotulo: "Mês", texto: (v) => rotuloDe(opcoesMes, v) },
    { param: "partido", rotulo: "Partido" },
    { param: "uf", rotulo: "UF" },
    { param: "categoria", rotulo: "Categoria", texto: (v) => rotuloDe(opcoesCategoria, v) },
  ];
  const filtrado = Boolean(busca.get("partido") || busca.get("uf") || busca.get("categoria"));

  return (
    <>
      <MetaPagina titulo={`Gastos da cota parlamentar em ${periodo}`} />
      <TituloPagina
        titulo="Gastos da cota parlamentar"
        descricao="A cota paga despesas do mandato: passagens, combustível, divulgação, escritório, alimentação e outras. Valores líquidos, já descontadas as glosas."
        acoes={
          <>
            <Link to="/fornecedores" className="botao">
              Fornecedores
            </Link>
            <CopiarLink />
          </>
        }
      />

      <BarraFiltros filtros={filtros}>
        <CampoSelecao nome="ano" rotulo="Ano" valor={String(p.ano)} todos={null} opcoes={opcoesAnos(anos)} colunas={4} />
        <CampoSelecao nome="mes" rotulo="Mês" todos="Ano inteiro" opcoes={opcoesMes} />
        <CampoSelecao nome="partido" rotulo="Partido" opcoes={opcoesSiglas(refs.partidos)} />
        <CampoSelecao nome="uf" rotulo="UF" todos="Todas" opcoes={opcoesUf} />
        <CampoSelecao nome="categoria" rotulo="Categoria" todos="Todas" opcoes={opcoesCategoria} className="sm:col-span-2" />
      </BarraFiltros>

      {p.lancamentos === 0 ? (
        <Secao>
          <Vazio />
        </Secao>
      ) : (
        <div className="space-y-6">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <CartaoMetrica rotulo={`Total em ${periodo}`} valor={moedaCompacta(p.total)} detalhe={moedaInteira(p.total)} metrica="gasto" periodo={periodo} />
            <CartaoMetrica rotulo="Média por deputado" valor={moedaCompacta(p.mediaPorDeputado)} detalhe={`entre ${numero(p.deputados)} deputados com gastos`} />
            <CartaoMetrica rotulo="Lançamentos" valor={numero(p.lancamentos)} detalhe={`média de ${moeda(p.total / p.lancamentos)}`} />
            <CartaoMetrica rotulo="Deputados" valor={numero(p.deputados)} detalhe="com ao menos um lançamento" />
          </div>

          {!p.mes && (
            <Secao
              titulo={`Gasto por mês em ${p.ano}`}
              descricao="Pelo mês de competência (o mês da cota a que o lançamento pertence; a nota fiscal pode ser de outro mês). Meses recentes podem estar incompletos."
            >
              <ColunasMensais serie={p.serieMensal} formatar={moeda} formatarEixo={moedaCompacta} />
              <Incorporar caminho="/incorporar/gastos" efetivos={{ ano: p.ano }} titulo={`Gastos da cota parlamentar por mês em ${p.ano}`} altura={420} />
            </Secao>
          )}

          <div className="grid gap-6 lg:grid-cols-2">
            <Secao titulo="Por categoria" descricao="Clique para filtrar a página pela categoria.">
              <BarrasHorizontais
                barras={p.porCategoria.slice(0, 12).map((c) => ({
                  chave: c.id,
                  rotulo: (
                    <Link
                      to={linkCom({ categoria: categoriaAtual === c.id ? null : c.id })}
                      preventScrollReset
                      className={categoriaAtual === c.id ? "font-semibold text-destaque-700 dark:text-destaque-300" : "hover:underline"}
                    >
                      {categoria(c.nome)}
                    </Link>
                  ),
                  valor: c.total,
                  texto: moedaCompacta(c.total),
                }))}
              />
            </Secao>

            <Secao
              titulo="Por partido"
              descricao="Média por deputado, para não favorecer bancadas grandes. A escala começa perto da menor média, para mostrar a diferença; pontos maiores são bancadas maiores."
            >
              <GraficoPontos
                pontos={[...p.porPartido]
                  .filter((x) => x.deputados >= 2)
                  .sort((a, b) => b.mediaPorDeputado - a.mediaPorDeputado)
                  .slice(0, 15)
                  .map((x) => ({
                    chave: x.partido,
                    rotulo: x.partido,
                    detalhe: `${numero(x.deputados)} dep.`,
                    valor: x.mediaPorDeputado,
                    peso: x.deputados,
                    href: linkCom({ partido: x.partido }),
                  }))}
                referencia={{ valor: p.mediaPorDeputado, rotulo: "Média da Câmara" }}
                formatar={moedaCompacta}
                formatarEixo={(v) => `R$ ${numero(Math.round(v / 1000))} mil`}
              />
            </Secao>
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Secao
              titulo="Deputados que mais gastaram"
              descricao={`${filtrado ? "Com os filtros aplicados" : `Em ${periodo}`}. Cada ponto é um deputado; em cor, os 15 maiores. Passe o mouse para ver o nome.`}
            >
              <DistribuicaoPontos
                itens={p.porDeputado.map((g) => ({
                  chave: g.deputado.id,
                  nome: nomeDeputado(g.deputado),
                  detalhe: partidoUf(g.deputado),
                  valor: g.total,
                  href: `/deputados/${g.deputado.id}`,
                }))}
                destacar={15}
                formatar={moedaCompacta}
              />
              <ol className="mt-6 flex flex-col gap-1 text-sm">
                {p.maioresDeputados.slice(0, 5).map((g, i) => (
                  <li key={g.deputado.id} className="flex items-baseline justify-between gap-3">
                    <span className="min-w-0 truncate">
                      <span className="suave tabular-nums">{i + 1}.</span>{" "}
                      <Link to={`/deputados/${g.deputado.id}`} className="hover:underline">
                        {nomeDeputado(g.deputado)}
                      </Link>{" "}
                      <span className="suave text-xs">{partidoUf(g.deputado)}</span>
                    </span>
                    <span className="font-medium tabular-nums">{moedaCompacta(g.total)}</span>
                  </li>
                ))}
              </ol>
              <Link to={`/deputados?ordenarPor=gasto`} className="link mt-3 inline-block text-sm">
                Lista completa, ordenada por gasto
              </Link>
            </Secao>

            <Secao
              titulo="Maiores fornecedores"
              descricao={`Em ${p.ano}${categoriaAtual ? ", na categoria escolhida" : ""}. Inclui companhias aéreas, que recebem as passagens.`}
              acoes={
                <Link to={`/fornecedores?ano=${p.ano}${categoriaAtual ? `&categoria=${categoriaAtual}` : ""}`} className="link text-sm">
                  Todos os fornecedores
                </Link>
              }
            >
              <ol className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
                {fornecedores.itens.map((f) => (
                  <li key={f.id} className="flex items-start justify-between gap-3 py-2">
                    <div className="min-w-0">
                      <Link to={`/fornecedores/${f.id}?ano=${p.ano}`} className="link">
                        {f.nome}
                      </Link>
                      <div className="suave text-xs tabular-nums">
                        {cnpjCpf(f.cnpjCpf)} · pago por {numero(f.deputados)} deputados
                      </div>
                    </div>
                    <span className="shrink-0 font-medium tabular-nums">{moedaCompacta(f.total)}</span>
                  </li>
                ))}
              </ol>
            </Secao>
          </div>

          {!busca.get("uf") && p.porUf.length > 0 && (
            <Secao
              titulo={`Média por deputado em cada UF${filtrado ? ", com os filtros aplicados" : ""}`}
              descricao="Cada quadrado é uma UF, na posição aproximada do mapa; quanto mais intensa a cor, maior a média. Clique para filtrar a página pela UF."
            >
              <MapaUf
                ufs={p.porUf.map((u) => ({ uf: u.uf, valor: u.mediaPorDeputado, deputados: u.deputados }))}
                href={(uf) => linkCom({ uf })}
                formatar={moedaCompacta}
                formatarCurto={(v) => `${numero(Math.round(v / 1000))} mil`}
              />
            </Secao>
          )}

          <Ressalva>
            Lançamentos de lideranças partidárias não entram nos totais por deputado. Partido e UF são os do deputado na data
            de cada despesa: quem trocou de partido aparece nos dois.
          </Ressalva>
        </div>
      )}
      <ComoCitar titulo={`Gastos da cota parlamentar em ${periodo}`} recursos={[...FONTES.deputados, ...FONTES.despesas]} anos={[p.ano]} efetivos={{ ano: p.ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
