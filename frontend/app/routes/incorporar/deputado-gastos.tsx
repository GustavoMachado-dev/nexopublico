import type { Route } from "./+types/deputado-gastos";
import { BarrasHorizontais } from "~/components/graficos";
import { MetaPagina } from "~/components/compartilhamento";
import { MolduraIncorporada } from "~/components/incorporar";
import { categoria, moeda, numero } from "~/lib/formato";
import { gastosDeputadoIncorporado } from "~/server/incorporar.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  return { gastos: await gastosDeputadoIncorporado(params.id, new URL(request.url).searchParams) };
}

export default function GastosDeputadoIncorporado({ loaderData }: Route.ComponentProps) {
  const { gastos: g } = loaderData;
  const ano = g.periodo.ano;
  const titulo = `${g.deputado.nome}: gastos da cota por categoria em ${ano}`;
  return (
    <>
      <MetaPagina titulo={titulo} indexar={false} />
      <MolduraIncorporada
        titulo={titulo}
        periodo={`Total: ${moeda(g.resumo.totalLiquido)} em ${numero(g.resumo.lancamentos)} lançamentos. Mediana anual dos deputados: ${moeda(g.resumo.medianaCamaraAnual)}.`}
        pagina={`/deputados/${g.deputado.id}?ano=${ano}`}
        ressalva="Valor líquido (documento menos glosa). Um valor incomum não indica irregularidade."
      >
        <BarrasHorizontais
          rotuloLargo
          barras={g.porCategoria.map((c) => ({ chave: c.id, rotulo: categoria(c.nome), valor: c.total, texto: moeda(c.total) }))}
        />
      </MolduraIncorporada>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
