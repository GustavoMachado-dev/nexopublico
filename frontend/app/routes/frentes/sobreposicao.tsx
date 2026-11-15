import { useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/sobreposicao";
import { Vazio } from "~/components/estados";
import { Alternancia, FiltroRapido } from "~/components/filtros";
import { BarrasHorizontais, EscalaSequencial } from "~/components/graficos";
import { corCalor, textoCalor } from "~/lib/cores";
import { ComoCalculamos, NumeroResumo, Secao } from "~/components/ui";
import { buscarSobreposicaoFrentes } from "~/server/analises.server";
import { referencias } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { fracao, indice, numero, tituloFrente } from "~/lib/formato";
import type { Sobreposicao } from "~/types/analises";
import type { FrenteRef } from "~/types/comum";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

/** Pares pedidos à API: os mais sobrepostos, base da matriz, das barras e da busca. */
const PARES = 150;
const TAMANHOS_MATRIZ = [10, 15, 20] as const;
const BARRAS = 25;

export async function loader({ request }: Route.LoaderArgs) {
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  const [pares, refs] = await Promise.all([buscarSobreposicaoFrentes(request, legislatura, PARES), referencias()]);
  return {
    pares,
    legislatura: legislatura ? Number(legislatura) : refs.legislaturaAtual,
    legislaturas: refs.legislaturas.map((l) => l.id),
  };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("frentes/sobreposicao", args);

/** Parte dos membros da frente menor que também está na maior (1 = a menor está contida na maior). */
const contencao = (p: Sobreposicao) => p.membrosEmComum / Math.min(p.membrosA, p.membrosB);

export default function SobreposicaoFrentes({ loaderData }: Route.ComponentProps) {
  const { pares, legislatura, legislaturas } = loaderData;
  const [busca] = useSearchParams();
  const [termo, setTermo] = useState("");
  const tamanho = TAMANHOS_MATRIZ.find((t) => String(t) === busca.get("matriz")) ?? TAMANHOS_MATRIZ[0];
  const porContencao = busca.get("ordem") === "contencao";
  const periodo = `${legislatura}ª legislatura`;

  const seletorLegislatura = legislaturas.length > 1 && (
    <FiltroRapido
      nome="legislatura"
      rotulo="Legislatura"
      rotuloVisivel={false}
      valor={String(legislatura)}
      opcoes={legislaturas.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
    />
  );

  if (pares.length === 0)
    return (
      <>
        <MetaPagina titulo="Sobreposição de frentes" />
        <Secao titulo="Sobreposição de frentes" acoes={seletorLegislatura}>
          <Vazio titulo="Sem frentes suficientes para comparar nesta legislatura" sugestao={null} />
        </Secao>
      </>
    );

  const normalizar = (s: string) => s.normalize("NFD").replace(/\p{Diacritic}/gu, "").toLocaleLowerCase("pt-BR");
  const filtro = normalizar(termo.trim());
  const casa = (f: FrenteRef) => filtro.length < 2 || normalizar(f.titulo).includes(filtro);
  const filtrados = pares.filter((p) => casa(p.frenteA) || casa(p.frenteB));

  const frequencia = new Map<number, { frente: FrenteRef; vezes: number }>();
  for (const p of filtrados) {
    for (const f of [p.frenteA, p.frenteB]) {
      const atual = frequencia.get(f.id) ?? { frente: f, vezes: 0 };
      atual.vezes += 1;
      frequencia.set(f.id, atual);
    }
  }
  const frentes = [...frequencia.values()]
    .sort((a, b) => b.vezes - a.vezes)
    .slice(0, tamanho)
    .map((x) => x.frente);
  const indicePar = new Map(pares.map((p) => [chave(p.frenteA.id, p.frenteB.id), p]));
  const minimo = Math.min(...pares.map((p) => p.jaccard));
  // A escala de calor vai do menor ao maior índice mostrado: de 0 a 1, os pares (todos acima do mínimo) ficariam na
  // mesma cor.
  const maximo = Math.max(...pares.map((p) => p.jaccard));
  const calor = (v: number) => (maximo > minimo ? (v - minimo) / (maximo - minimo) : 0.5);
  const ordenados = [...filtrados].sort((a, b) => (porContencao ? contencao(b) - contencao(a) : b.jaccard - a.jaccard));
  const contidas = pares.filter((p) => contencao(p) >= 0.9).length;

  return (
    <div className="space-y-6">
      <MetaPagina titulo="Sobreposição de frentes" />
      <Secao
        titulo="Sobreposição de frentes"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais frentes parlamentares reúnem praticamente os mesmos deputados.
            <ComoCalculamos metrica="sobreposicaoFrentes" periodo={periodo} />
          </span>
        }
        acoes={seletorLegislatura}
      >
        <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
          <div>
            <h3 className="font-semibold">O que a análise mostra</h3>
            <p className="suave mt-1">
              Uma frente parlamentar é uma associação registrada na Câmara em torno de um tema ou setor, e cada deputado pode aderir a
              várias. Quando duas frentes têm quase os mesmos membros, elas têm a mesma base de apoio. Isso costuma acontecer com
              frentes do mesmo setor, ou quando uma trata de um recorte do tema da outra. A análise ajuda a identificar esses blocos e
              as frentes que repetem a composição de outras.
            </p>
          </div>
          <div>
            <h3 className="font-semibold">Como ler os números</h3>
            <ul className="suave mt-1 list-disc space-y-1 pl-5">
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Índice de Jaccard</span> (0 a 1): membros em comum ÷
                membros das duas frentes juntas. Fica alto só quando as duas frentes são parecidas no total.
              </li>
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Da menor na maior</span>: parte dos membros da frente
                menor que também está na maior. Perto de 100%, a menor está quase contida na maior, mesmo que o Jaccard seja baixo
                por causa da diferença de tamanho.
              </li>
              <li>Ser membro significa ter aderido à frente. A adesão não mede atuação nem votos.</li>
            </ul>
          </div>
        </div>
        <dl className="mt-4 grid gap-x-6 gap-y-3 border-t border-slate-200 pt-4 text-sm sm:grid-cols-3 dark:border-slate-700">
          <NumeroResumo rotulo="Pares analisados" valor={numero(pares.length)} detalhe="os mais sobrepostos, entre frentes com 20 membros ou mais" />
          <NumeroResumo rotulo="Maior índice de Jaccard" valor={indice(maximo)} detalhe={tituloPar(pares[0])} />
          <NumeroResumo
            rotulo="Pares com a menor quase contida na maior"
            valor={numero(contidas)}
            detalhe="90% ou mais dos membros da menor também estão na maior"
          />
        </dl>
      </Secao>

      <div className="flex flex-wrap items-end gap-x-4 gap-y-3">
        <label className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Filtrar por frente</span>
          <input
            type="search"
            value={termo}
            onChange={(e) => setTermo(e.target.value)}
            placeholder="Ex.: agropecuária, saúde"
            className="campo w-64 py-1.5"
          />
        </label>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Frentes no mapa de calor</span>
          <Alternancia
            rotulo="Frentes no mapa de calor"
            opcoes={TAMANHOS_MATRIZ.map((t) => ({
              chave: String(t),
              texto: String(t),
              mudancas: { matriz: t === TAMANHOS_MATRIZ[0] ? null : t },
              ativa: t === tamanho,
            }))}
          />
        </div>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Ordenar pares por</span>
          <Alternancia
            rotulo="Ordenar pares por"
            opcoes={[
              { chave: "jaccard", texto: "Índice de Jaccard", mudancas: { ordem: null }, ativa: !porContencao },
              { chave: "contencao", texto: "Da menor na maior", mudancas: { ordem: "contencao" }, ativa: porContencao },
            ]}
          />
        </div>
        {filtro.length >= 2 && (
          <p className="suave pb-1.5 text-sm">
            {numero(filtrados.length)} de {numero(pares.length)} pares envolvem frentes com “{termo.trim()}” no nome.
          </p>
        )}
      </div>

      {filtrados.length === 0 ? (
        <Vazio titulo="Nenhum par com essa frente entre os mais sobrepostos" sugestao="Tente outro termo." />
      ) : (
        <>
          <Secao
            titulo="Mapa de calor"
            descricao={`As ${numero(frentes.length)} frentes que mais aparecem entre os pares${filtro.length >= 2 ? " filtrados" : ""}. Cada célula é o índice de Jaccard do par, do verde (menor índice mostrado) ao vermelho (maior): quanto mais quente, mais membros em comum.`}
          >
            <div className="mb-3">
              <EscalaSequencial rotulo="Índice de Jaccard" min={minimo} max={maximo} cor={(v) => corCalor(calor(v))} formatar={indice} />
            </div>
            <div className="overflow-x-auto">
              <table className="border-separate border-spacing-0.5 text-xs">
                <thead>
                  <tr>
                    <th />
                    {frentes.map((f, i) => (
                      <th key={f.id} scope="col" className="w-12 text-center font-semibold" title={f.titulo}>
                        <Link to={`/frentes/${f.id}`} className="block rounded hover:underline" aria-label={f.titulo}>
                          {i + 1}
                        </Link>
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
                            style={par ? { backgroundColor: corCalor(calor(par.jaccard)), color: textoCalor(calor(par.jaccard)) } : undefined}
                            title={
                              par
                                ? `${linha.titulo} × ${coluna.titulo}: Jaccard ${indice(par.jaccard)}, ${numero(par.membrosEmComum)} em comum, ${fracao(contencao(par), 0)} da menor na maior`
                                : `Abaixo de ${indice(minimo)}`
                            }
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
              Células com “·”: índice abaixo de {indice(minimo)}, fora dos {numero(pares.length)} pares mais sobrepostos. Passe o mouse
              sobre uma célula para ver os membros em comum.
            </p>
          </Secao>

          <Secao
            titulo={porContencao ? "Pares em que a menor frente está mais contida na maior" : "Pares com mais membros em comum"}
            descricao={`Os ${numero(Math.min(BARRAS, ordenados.length))} primeiros. Entre parênteses, o número de membros de cada frente.`}
          >
            <BarrasHorizontais
              rotuloLargo
              barras={ordenados.slice(0, BARRAS).map((p) => ({
                chave: chave(p.frenteA.id, p.frenteB.id),
                rotulo: (
                  <span className="whitespace-normal">
                    <Link to={`/frentes/${p.frenteA.id}`} className="hover:underline">
                      {tituloFrente(p.frenteA.titulo)}
                    </Link>{" "}
                    <span className="suave text-xs tabular-nums">({numero(p.membrosA)})</span> <span className="suave">×</span>{" "}
                    <Link to={`/frentes/${p.frenteB.id}`} className="hover:underline">
                      {tituloFrente(p.frenteB.titulo)}
                    </Link>{" "}
                    <span className="suave text-xs tabular-nums">({numero(p.membrosB)})</span>
                  </span>
                ),
                detalhe: porContencao
                  ? `${numero(p.membrosEmComum)} em comum · Jaccard ${indice(p.jaccard)}`
                  : `${numero(p.membrosEmComum)} em comum · ${fracao(contencao(p), 0)} da menor na maior`,
                valor: porContencao ? contencao(p) : p.jaccard,
                texto: porContencao ? fracao(contencao(p), 0) : `Jaccard ${indice(p.jaccard)}`,
              }))}
            />
          </Secao>
        </>
      )}
      <ComoCitar titulo={`Sobreposição de frentes na ${legislatura}ª legislatura`} recursos={FONTES.frentes} efetivos={{ legislatura }} />
    </div>
  );
}

const chave = (a: number, b: number) => (a < b ? `${a}-${b}` : `${b}-${a}`);

const tituloPar = (p: Sobreposicao) => `${tituloFrente(p.frenteA.titulo)} × ${tituloFrente(p.frenteB.titulo)}`;

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
