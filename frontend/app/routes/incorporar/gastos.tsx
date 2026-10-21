import type { Route } from "./+types/gastos";
import { ColunasMensais } from "~/components/graficos";
import { MetaPagina } from "~/components/compartilhamento";
import { MolduraIncorporada } from "~/components/incorporar";
import { moeda, moedaCompacta } from "~/lib/formato";
import { panoramaIncorporado } from "~/server/incorporar.server";

export async function loader({ request }: Route.LoaderArgs) {
  return { panorama: await panoramaIncorporado(new URL(request.url).searchParams) };
}

export default function GastosIncorporado({ loaderData }: Route.ComponentProps) {
  const { panorama: p } = loaderData;
  return (
    <>
      <MetaPagina titulo={`Gastos da cota parlamentar por mês em ${p.ano}`} indexar={false} />
      <MolduraIncorporada
        titulo={`Gastos da cota parlamentar por mês em ${p.ano}`}
        periodo={`Soma do valor líquido dos lançamentos de todos os deputados, por mês de competência. Total: ${moeda(p.total)}.`}
        pagina={`/gastos?ano=${p.ano}`}
        ressalva="A Câmara pode publicar lançamentos com atraso: os meses mais recentes podem estar incompletos."
      >
        <ColunasMensais serie={p.serieMensal} formatar={moeda} formatarEixo={moedaCompacta} />
      </MolduraIncorporada>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
