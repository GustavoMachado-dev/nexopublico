import { useEffect, useState } from "react";

export type GrupoSumario = { titulo: string; itens: { id: string; titulo: string }[] };

/**
 * Sumário de uma página longa ("Nesta página"). "coluna": fixa ao lado do conteúdo, com a seção visível em destaque;
 * "linha": atalhos lado a lado no topo, para telas estreitas (só abaixo do xl). Sem JavaScript, as âncoras funcionam.
 */
export function SumarioPagina({ grupos, forma }: { grupos: GrupoSumario[]; forma: "linha" | "coluna" }) {
  const ativa = useSecaoVisivel(forma === "coluna" ? grupos.flatMap((g) => g.itens.map((i) => i.id)) : []);
  if (forma === "linha") {
    return (
      <nav aria-label="Nesta página" className="-mx-3 overflow-x-auto px-3 xl:hidden">
        <ul className="flex gap-2 pb-1">
          {grupos.flatMap((g) => g.itens).map((i) => (
            <li key={i.id}>
              <a href={`#${i.id}`} className="chip whitespace-nowrap hover:border-marca-400">
                {i.titulo}
              </a>
            </li>
          ))}
        </ul>
      </nav>
    );
  }
  return (
    <nav aria-label="Nesta página" className="sticky top-20 max-h-[calc(100dvh-6rem)] overflow-y-auto">
      <div className="rotulo mb-3">Nesta página</div>
      <ol className="space-y-4 border-l border-slate-200 dark:border-slate-700">
        {grupos.map((g) => (
          <li key={g.titulo}>
            <div className="mb-1 pl-4 text-xs font-semibold text-slate-900 dark:text-slate-100">{g.titulo}</div>
            <ul className="space-y-0.5">
              {g.itens.map((i) => (
                <li key={i.id}>
                  <a
                    href={`#${i.id}`}
                    aria-current={ativa === i.id ? "location" : undefined}
                    className="-ml-px block border-l-2 border-transparent py-1 pl-4 text-sm text-slate-600 hover:border-slate-400 hover:text-slate-900 aria-[current]:border-marca-600 aria-[current]:font-medium aria-[current]:text-marca-800 dark:text-slate-400 dark:hover:text-slate-100 dark:aria-[current]:border-marca-400 dark:aria-[current]:text-marca-300"
                  >
                    {i.titulo}
                  </a>
                </li>
              ))}
            </ul>
          </li>
          ))}
        </ol>
      </nav>
  );
}

/** Id da seção mais alta que está na faixa superior da tela. */
function useSecaoVisivel(ids: string[]): string | null {
  const [ativa, setAtiva] = useState<string | null>(null);
  const chave = ids.join(",");
  useEffect(() => {
    const elementos = chave
      .split(",")
      .map((id) => document.getElementById(id))
      .filter((e): e is HTMLElement => e != null);
    const visiveis = new Set<string>();
    const observador = new IntersectionObserver(
      (entradas) => {
        for (const e of entradas) {
          if (e.isIntersecting) visiveis.add(e.target.id);
          else visiveis.delete(e.target.id);
        }
        const primeira = elementos.find((el) => visiveis.has(el.id));
        if (primeira) setAtiva(primeira.id);
      },
      { rootMargin: "-80px 0px -55% 0px" },
    );
    elementos.forEach((el) => observador.observe(el));
    return () => observador.disconnect();
  }, [chave]);
  return ativa;
}
