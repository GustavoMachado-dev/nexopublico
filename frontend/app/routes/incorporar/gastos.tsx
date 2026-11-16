import type { Route } from "./+types/gastos";
import { MonthlyColumns } from "~/components/graficos";
import { PageMeta } from "~/components/compartilhamento";
import { EmbeddedFrame } from "~/components/incorporar";
import { currency, compactCurrency } from "~/lib/formato";
import { embeddedOverview } from "~/server/incorporar.server";

export async function loader({ request }: Route.LoaderArgs) {
  return { panorama: await embeddedOverview(new URL(request.url).searchParams) };
}

export default function EmbeddedSpending({ loaderData }: Route.ComponentProps) {
  const { panorama: p } = loaderData;
  return (
    <>
      <PageMeta titulo={`Gastos da cota parlamentar por mês em ${p.ano}`} index={false} />
      <EmbeddedFrame
        titulo={`Gastos da cota parlamentar por mês em ${p.ano}`}
        period={`Soma do valor líquido dos lançamentos de todos os deputados, por mês de competência. Total: ${currency(p.total)}.`}
        pagina={`/gastos?ano=${p.ano}`}
        caveat="A Câmara pode publicar lançamentos com atraso: os meses mais recentes podem estar incompletos."
      >
        <MonthlyColumns series={p.serieMensal} format={currency} formatAxis={compactCurrency} />
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
