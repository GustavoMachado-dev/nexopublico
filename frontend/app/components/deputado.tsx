import { useState } from "react";
import { Link } from "react-router";
import { nomeDeputado, partidoUf } from "~/lib/formato";
import type { DeputadoRef } from "~/types/comum";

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
