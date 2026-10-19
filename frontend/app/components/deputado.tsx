import { useState } from "react";
import { Link } from "react-router";
import { moedaCompacta, nomeDeputado, partidoUf } from "~/lib/formato";
import type { DeputadoRef } from "~/types/comum";
import type { DeputadoListagem } from "~/types/deputados";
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
export function CartaoDeputado({ d }: { d: DeputadoListagem }) {
  const m = d.metricas;
  return (
    <Link to={`/deputados/${d.id}`} className="cartao flex h-full flex-col p-4 transition hover:border-destaque-300 dark:hover:border-destaque-700">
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
      <dl className="mt-4 grid grid-cols-3 gap-2 text-center">
        <div>
          <dt className="suave text-[11px]">Gasto</dt>
          <dd className="text-sm font-semibold tabular-nums">{moedaCompacta(m.gasto)}</dd>
        </div>
        <div>
          <dt className="suave text-[11px]">Presença</dt>
          <dd className="text-sm font-semibold tabular-nums">
            <ValorIndicador indicador={m.presencaVotacoes} />
          </dd>
        </div>
        <div>
          <dt className="suave text-[11px]">Fidelidade</dt>
          <dd className="text-sm font-semibold tabular-nums">
            <ValorIndicador indicador={m.fidelidadePartidaria} />
          </dd>
        </div>
      </dl>
    </Link>
  );
}
