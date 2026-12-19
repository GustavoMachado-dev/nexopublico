/**
 * Embeddable chart of a deputy's allowance spending by category in a year.
 *
 * @module ~/routes/embed/deputy-spending
 * @layer presentation
 * @route /incorporar/deputados/:id/gastos
 */
import type { Route } from "./+types/deputy-spending";
import { HorizontalBars } from "~/components/charts";
import { PageMeta } from "~/components/sharing";
import { EmbeddedFrame } from "~/components/embed";
import { category, currency, number } from "~/lib/format";
import { embeddedDeputySpending } from "~/server/embed.server";

export async function loader({ request, params }: Route.LoaderArgs) {
  return { spending: await embeddedDeputySpending(params.id, new URL(request.url).searchParams) };
}

export default function EmbeddedDeputySpending({ loaderData }: Route.ComponentProps) {
  const { spending: g } = loaderData;
  const year = g.periodo.ano;
  const title = `${g.deputado.nome}: gastos da cota por categoria em ${year}`;

  return (
    <>
      <PageMeta title={title} index={false} />
      <EmbeddedFrame
        title={title}
        period={`Total: ${currency(g.resumo.totalLiquido)} em ${number(g.resumo.lancamentos)} lançamentos. Mediana anual dos deputados: ${currency(g.resumo.medianaCamaraAnual)}.`}
        page={`/deputados/${g.deputado.id}?ano=${year}`}
        caveat="Valor líquido (documento menos glosa). Um valor incomum não indica irregularidade."
      >
        <HorizontalBars
          wideLabel
          bars={g.porCategoria.map((c) => ({ key: c.id, label: category(c.nome), value: c.total, text: currency(c.total) }))}
        />
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
