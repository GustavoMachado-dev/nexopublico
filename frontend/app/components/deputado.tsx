import { useState } from "react";
import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputadoLoader } from "~/routes/deputado/layout";
import { anosDaLegislatura, FONTES } from "~/lib/citacao";
import { moedaCompacta, nomeDeputado, partidoUf } from "~/lib/formato";
import type { Efetivos } from "~/lib/link-permanente";
import { useReferencias } from "~/lib/use-referencias";
import type { DeputadoRef } from "~/types/comum";
import type { DeputadoListagem } from "~/types/deputados";
import { ComoCitar } from "./citacao";
import { Minigrafico } from "./comparacao";
import { IconeRelogio } from "./icones";
import { Selo, ValorIndicador } from "./ui";

const TAMANHOS = {
  p: "size-8 text-xs",
  m: "size-12 text-sm",
  g: "size-24 text-2xl",
} as const;

/** Foto oficial da Câmara; sem foto (ou se ela falhar), as iniciais. */
export function Avatar({
  nome,
  urlFoto,
  tamanho = "m",
}: {
  nome: string;
  urlFoto?: string | null;
  tamanho?: keyof typeof TAMANHOS;
}) {
  const [falhou, setFalhou] = useState(false);
  const iniciais = nome
    .split(/\s+/)
    .filter((p) => p.length > 2 || /^[A-ZÁÉÍÓÚ]/.test(p))
    .slice(0, 2)
    .map((p) => p[0])
    .join("")
    .toUpperCase();
  const classe = `${TAMANHOS[tamanho]} shrink-0 rounded-full`;

  if (!urlFoto || falhou) {
    return (
      <span
        aria-hidden="true"
        className={`${classe} inline-flex items-center justify-center bg-slate-200 font-semibold text-slate-600 dark:bg-slate-700 dark:text-slate-300`}
      >
        {iniciais}
      </span>
    );
  }
  return (
    <img
      src={urlFoto}
      alt=""
      loading="lazy"
      decoding="async"
      onError={() => setFalhou(true)}
      className={`${classe} bg-slate-200 object-cover object-top dark:bg-slate-700`}
    />
  );
}

/** Foto da Câmara a partir do id (para listas que só trazem a referência do deputado). */
export const fotoDeputado = (id: number) => `https://www.camara.leg.br/internet/deputado/bandep/${id}.jpg`;

/** "Nome (PT-SP)" com link para o perfil. */
export function LinkDeputado({ deputado, mostrarPartido = true }: { deputado: DeputadoRef; mostrarPartido?: boolean }) {
  const sigla = partidoUf(deputado);
  return (
    <span>
      <Link to={`/deputados/${deputado.id}`} className="link">
        {nomeDeputado(deputado)}
      </Link>
      {mostrarPartido && sigla && <span className="suave ml-1 text-xs whitespace-nowrap">{sigla}</span>}
    </span>
  );
}

/** Cartão da listagem de deputados (visão em grade), com as métricas principais. */
/** Sem lançamentos e sem votações no período: nenhum número a mostrar (o zero seria uma medida que não existe). */
export function foraDeExercicio(d: DeputadoListagem) {
  return d.metricas.lancamentos === 0 && d.metricas.presencaVotacoes.percentual == null;
}

export function CartaoDeputado({ d }: { d: DeputadoListagem }) {
  const m = d.metricas;
  return (
    <Link to={`/deputados/${d.id}`} className="cartao flex h-full flex-col p-3 transition hover:border-destaque-300 sm:p-6 dark:hover:border-destaque-700">
      <div className="flex items-center gap-3">
        <Avatar nome={d.nome} urlFoto={d.urlFoto} />
        <div className="min-w-0">
          <div className="truncate font-semibold">{d.nome}</div>
          <div className="suave text-sm">
            {[d.partido, d.uf].filter(Boolean).join(" · ")}
            {d.situacao && d.situacao !== "Exercício" && (
              <span className="ml-1.5">
                <Selo>{d.situacao}</Selo>
              </span>
            )}
          </div>
        </div>
      </div>
      {foraDeExercicio(d) ? (
        <p className="suave mt-6 flex items-center gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <IconeRelogio className="size-3.5" /> Fora de exercício no período
        </p>
      ) : (
        // Uma linha por métrica (rótulo à esquerda, valor à direita): os valores nunca disputam a largura do cartão.
        <dl className="mt-6 flex flex-col gap-1.5 border-t border-slate-200 pt-3 text-sm dark:border-slate-700">
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Gasto</dt>
            <dd className="font-semibold whitespace-nowrap tabular-nums">{moedaCompacta(m.gasto)}</dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Presença</dt>
            <dd className="font-semibold tabular-nums">
              <ValorIndicador indicador={m.presencaVotacoes} />
            </dd>
          </div>
          <div className="flex items-baseline justify-between gap-3">
            <dt className="suave">Fidelidade</dt>
            <dd className="font-semibold tabular-nums">
              <ValorIndicador indicador={m.fidelidadePartidaria} />
            </dd>
          </div>
        </dl>
      )}
      {d.gastoMensal && !foraDeExercicio(d) && (
        <div className="mt-3">
          <Minigrafico valores={d.gastoMensal.valores} ano={d.gastoMensal.ano} formatar={moedaCompacta} />
        </div>
      )}
    </Link>
  );
}

/**
 * "Como citar" das abas do deputado: o título leva o nome, a legislatura vem do perfil (layout) e os arquivos
 * anuais são os anos da legislatura, a não ser que a aba informe outros.
 *
 * @param assunto  O que a aba mostra ("gastos da cota parlamentar em 2025").
 * @param anos     Anos dos arquivos; null para todos os anos carregados.
 */
export function ComoCitarDeputado({
  assunto,
  recursos,
  anos,
  efetivos,
}: {
  assunto: string;
  recursos: readonly string[];
  anos?: readonly number[] | null;
  efetivos?: Efetivos;
}) {
  const perfil = useRouteLoaderData<typeof deputadoLoader>("routes/deputado/layout")?.perfil;
  const { legislaturas } = useReferencias();
  if (!perfil) return null;
  return (
    <ComoCitar
      titulo={`${perfil.nome}: ${assunto}`}
      recursos={[...FONTES.deputados, ...recursos]}
      anos={anos === null ? undefined : (anos ?? anosDaLegislatura(legislaturas, perfil.legislatura))}
      efetivos={{ legislatura: perfil.legislatura, ...efetivos }}
    />
  );
}
