import type { Route } from "./+types/deputado-gastos";
import { HorizontalBars } from "~/components/graficos";
import { PageMeta } from "~/components/compartilhamento";
import { EmbeddedFrame } from "~/components/incorporar";
import { category, currency, number } from "~/lib/formato";
import { embeddedDeputySpending } from "~/server/incorporar.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  return { gastos: await embeddedDeputySpending(params.id, new URL(request.url).searchParams) };
}

export default function EmbeddedDeputySpending({ loaderData }: Route.ComponentProps) {
  const { gastos: g } = loaderData;
  const year = g.periodo.ano;
  const title = `${g.deputado.nome}: gastos da cota por categoria em ${year}`;
  return (
    <>
      <PageMeta titulo={title} indexar={false} />
      <EmbeddedFrame
        titulo={title}
        periodo={`Total: ${currency(g.resumo.totalLiquido)} em ${number(g.resumo.lancamentos)} lançamentos. Mediana anual dos deputados: ${currency(g.resumo.medianaCamaraAnual)}.`}
        pagina={`/deputados/${g.deputado.id}?ano=${year}`}
        ressalva="Valor líquido (documento menos glosa). Um valor incomum não indica irregularidade."
      >
        <HorizontalBars
          rotuloLargo
          barras={g.porCategoria.map((c) => ({ chave: c.id, rotulo: category(c.nome), valor: c.total, texto: currency(c.total) }))}
        />
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
