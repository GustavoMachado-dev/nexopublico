import { Link } from "react-router";
import type { Route } from "./+types/analises.frentes";
import { ErroRota, Vazio } from "~/components/estados";
import { BarrasHorizontais } from "~/components/graficos";
import { ComoCalculamos, Secao } from "~/components/ui";
import { buscarSobreposicaoFrentes } from "~/server/analises.server";
import { indice, numero, tituloFrente } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Sobreposicao } from "~/types/analises";
import type { FrenteRef } from "~/types/comum";

/** Frentes na matriz: as que mais aparecem entre os pares mais sobrepostos. */
const NA_MATRIZ = 10;

export async function loader({ request }: Route.LoaderArgs) {
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  return { pares: await buscarSobreposicaoFrentes(request, legislatura, 80) };
}

export const shouldRevalidate = seUrlMudou;

export default function SobreposicaoFrentes({ loaderData }: Route.ComponentProps) {
  const { pares } = loaderData;
  if (pares.length === 0)
    return (
      <>
        <title>Sobreposição de frentes — NexoPúblico</title>
        <Vazio titulo="Sem frentes suficientes para comparar" sugestao={null} />
      </>
    );

  const frequencia = new Map<number, { frente: FrenteRef; vezes: number }>();
  for (const p of pares) {
    for (const f of [p.frenteA, p.frenteB]) {
      const atual = frequencia.get(f.id) ?? { frente: f, vezes: 0 };
      atual.vezes += 1;
      frequencia.set(f.id, atual);
    }
  }
  const frentes = [...frequencia.values()]
    .sort((a, b) => b.vezes - a.vezes)
    .slice(0, NA_MATRIZ)
    .map((x) => x.frente);
  const indicePar = new Map(pares.map((p) => [chave(p.frenteA.id, p.frenteB.id), p]));
  const minimo = Math.min(...pares.map((p) => p.jaccard));

  return (
    <div className="space-y-6">
      <title>Sobreposição de frentes — NexoPúblico</title>
      <Secao
        titulo="Mapa de calor das frentes mais sobrepostas"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quanto mais escura a célula, mais deputados as duas frentes têm em comum (índice de 0 a 1).
            <ComoCalculamos metrica="sobreposicaoFrentes" />
          </span>
        }
      >
        <div className="overflow-x-auto">
          <table className="border-separate border-spacing-0.5 text-xs">
            <thead>
              <tr>
                <th />
                {frentes.map((f, i) => (
                  <th key={f.id} scope="col" className="w-12 text-center font-semibold" title={f.titulo}>
                    {i + 1}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {frentes.map((linha, i) => (
                <tr key={linha.id}>
                  <th scope="row" className="max-w-72 pr-2 text-left font-normal">
                    <Link to={`/frentes/${linha.id}`} className="line-clamp-1 hover:underline" title={linha.titulo}>
                      <span className="font-semibold">{i + 1}.</span> {tituloFrente(linha.titulo)}
                    </Link>
                  </th>
                  {frentes.map((coluna) => {
                    if (coluna.id === linha.id) return <td key={coluna.id} className="h-10 w-12 rounded bg-slate-100 dark:bg-slate-800" />;
                    const par = indicePar.get(chave(linha.id, coluna.id));
                    return (
                      <td
                        key={coluna.id}
                        className="h-10 w-12 rounded text-center tabular-nums"
                        style={par ? { backgroundColor: corCalor(par.jaccard), color: par.jaccard > 0.55 ? "white" : "var(--color-destaque-950)" } : undefined}
                        title={par ? `${linha.titulo} × ${coluna.titulo}: ${indice(par.jaccard)} (${par.membrosEmComum} em comum)` : `Abaixo de ${indice(minimo)}`}
                      >
                        {par ? indice(par.jaccard) : <span className="suave">·</span>}
                      </td>
                    );
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="suave mt-3 text-xs">
          Células com “·”: sobreposição abaixo de {indice(minimo)} (fora dos {numero(pares.length)} pares mais sobrepostos). Só entram frentes
          com pelo menos 20 deputados.
        </p>
      </Secao>

      <Secao titulo="Pares com mais membros em comum">
        <BarrasHorizontais
          rotuloLargo
          barras={pares.slice(0, 25).map((p) => ({
            chave: chave(p.frenteA.id, p.frenteB.id),
            rotulo: (
              <span className="whitespace-normal">
                <Link to={`/frentes/${p.frenteA.id}`} className="hover:underline">
                  {tituloFrente(p.frenteA.titulo)}
                </Link>{" "}
                <span className="suave">×</span>{" "}
                <Link to={`/frentes/${p.frenteB.id}`} className="hover:underline">
                  {tituloFrente(p.frenteB.titulo)}
                </Link>
              </span>
            ),
            detalhe: `${numero(p.membrosEmComum)} em comum`,
            valor: p.jaccard,
            texto: indice(p.jaccard),
          }))}
        />
      </Secao>
    </div>
  );
}

const chave = (a: number, b: number) => (a < b ? `${a}-${b}` : `${b}-${a}`);

/** Escala de uma cor só (azul petróleo), mais escura quanto maior o índice. */
function corCalor(valor: number) {
  const t = Math.max(0, Math.min(1, valor));
  return `color-mix(in oklab, var(--color-destaque-700) ${Math.round(15 + t * 85)}%, var(--color-destaque-50))`;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
