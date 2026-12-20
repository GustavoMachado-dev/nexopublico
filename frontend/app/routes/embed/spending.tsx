/**
 * Embeddable chart of the Chamber's monthly allowance spending in a year.
 *
 * @module ~/routes/embed/spending
 * @layer presentation
 * @route /incorporar/gastos
 */
import type { Route } from "./+types/spending";
import { MonthlyColumns } from "~/components/charts";
import { PageMeta } from "~/components/sharing";
import { EmbeddedFrame } from "~/components/embed";
import { currency, compactCurrency } from "~/lib/format";
import { embeddedOverview } from "~/server/embed.server";

export async function loader({ request }: Route.LoaderArgs) {
  return { overview: await embeddedOverview(new URL(request.url).searchParams) };
}

export default function EmbeddedSpending({ loaderData }: Route.ComponentProps) {
  const { overview: p } = loaderData;

  return (
    <>
      <PageMeta title={`Gastos da cota parlamentar por mês em ${p.ano}`} index={false} />
      <EmbeddedFrame
        title={`Gastos da cota parlamentar por mês em ${p.ano}`}
        period={`Soma do valor líquido dos lançamentos de todos os deputados, por mês de competência. Total: ${currency(p.total)}.`}
        page={`/gastos?ano=${p.ano}`}
        caveat="A Câmara pode publicar lançamentos com atraso: os meses mais recentes podem estar incompletos."
      >
        <MonthlyColumns
          series={p.serieMensal}
          format={currency}
          formatAxis={compactCurrency}
          formatShort={(v) => `${(v / 1e6).toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 })} mi`}
        />
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
