import type { Route } from "./+types/trajetoria";
import { Vazio } from "~/components/estados";
import { Secao, Selo } from "~/components/ui";
import { comCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import { buscarTrajetoriaDeputado } from "~/server/deputados.server";
import type { Mandato } from "~/types/deputados";
import { idDaRota } from "~/lib/url";
import { ComoCitarDeputado } from "~/components/deputado";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  return { mandatos: await buscarTrajetoriaDeputado(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputado/trajetoria", args);

type Periodo = Mandato & { mudouDePartido: string | null };

/**
 * A Câmara registra cada mudança de situação como um período; registros de um dia só (ex.: "Fim de
 * Mandato" no último dia) se repetem e ficam de fora, exceto quando são o único registro da legislatura.
 */
function organizar(mandatos: readonly Mandato[]): { legislatura: number; periodos: Periodo[] }[] {
  const ordenados = [...mandatos].sort(
    (a, b) => a.legislatura - b.legislatura || (a.inicio ?? "").localeCompare(b.inicio ?? ""),
  );
  const porLegislatura = new Map<number, Mandato[]>();
  for (const m of ordenados) {
    const lista = porLegislatura.get(m.legislatura) ?? [];
    lista.push(m);
    porLegislatura.set(m.legislatura, lista);
  }

  let partidoAnterior: string | null = null;
  const grupos: { legislatura: number; periodos: Periodo[] }[] = [];
  for (const [legislatura, lista] of porLegislatura) {
    const uteis = lista.filter((m) => m.inicio !== m.fim);
    const periodos = (uteis.length ? uteis : lista.slice(-1)).map((m) => {
      const mudou = partidoAnterior && m.partido && m.partido !== partidoAnterior ? partidoAnterior : null;
      if (m.partido) partidoAnterior = m.partido;
      return { ...m, mudouDePartido: mudou };
    });
    grupos.push({ legislatura, periodos });
  }
  return grupos.reverse();
}

export default function Trajetoria({ loaderData }: Route.ComponentProps) {
  const grupos = organizar(loaderData.mandatos);
  if (grupos.length === 0) return <Vazio titulo="Sem mandatos registrados" sugestao={null} />;

  return (
    <>
      <Secao titulo="Trajetória na Câmara" descricao="Partido, UF e situação em cada legislatura, do mais recente ao mais antigo.">
        <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
          {grupos.map((g) => (
            <li key={g.legislatura} className="mb-6 ml-5 last:mb-0">
              <span className="absolute -left-[7px] mt-1.5 size-3 rounded-full border-2 border-white bg-destaque-600 dark:border-slate-900 dark:bg-destaque-400" />
              <h3 className="font-semibold">{g.legislatura}ª legislatura</h3>
              <ul className="mt-1 space-y-1.5 text-sm">
                {g.periodos.map((p, i) => (
                  <li key={i} className="flex flex-wrap items-center gap-x-2 gap-y-1">
                    <span className="suave tabular-nums">
                      {data(p.inicio)} – {data(p.fim)}
                    </span>
                    <span className="font-medium">
                      {p.partido ?? "sem partido"} · {p.uf}
                    </span>
                    {p.situacao && <Selo>{p.situacao}</Selo>}
                    {p.condicao && p.condicao !== "Titular" && <Selo>{p.condicao}</Selo>}
                    {p.mudouDePartido && (
                      <Selo tom="aviso">
                        trocou {p.mudouDePartido} → {p.partido}
                      </Selo>
                    )}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ol>
      </Secao>
      <ComoCitarDeputado assunto="trajetória de mandatos e partidos" recursos={[]} anos={null} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
