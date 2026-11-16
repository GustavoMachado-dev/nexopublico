import { useEffect, useState } from "react";

export type SummaryGroup = { titulo: string; itens: { id: string; titulo: string }[] };

/**
 * Table of contents for a long page ("Nesta página"). "coluna": sticky beside the content, with the visible section
 * highlighted; "linha": shortcuts side by side at the top, for narrow screens (only below xl). Without JavaScript,
 * the anchors still work.
 */
export function PageSummary({ groups: groups, shape: shape }: { groups: SummaryGroup[]; shape: "linha" | "coluna" }) {
  const active = useVisibleSection(shape === "coluna" ? groups.flatMap((g) => g.itens.map((i) => i.id)) : []);
  if (shape === "linha") {
    return (
      <nav aria-label="Nesta página" className="-mx-3 overflow-x-auto px-3 xl:hidden">
        <ul className="flex gap-2 pb-1">
          {groups.flatMap((g) => g.itens).map((i) => (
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
        {groups.map((g) => (
          <li key={g.titulo}>
            <div className="mb-1 pl-4 text-xs font-semibold text-slate-900 dark:text-slate-100">{g.titulo}</div>
            <ul className="space-y-0.5">
              {g.itens.map((i) => (
                <li key={i.id}>
                  <a
                    href={`#${i.id}`}
                    aria-current={active === i.id ? "location" : undefined}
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

/** Id of the topmost section within the upper band of the screen. */
function useVisibleSection(ids: string[]): string | null {
  const [active, setActiveId] = useState<string | null>(null);
  const key = ids.join(",");
  useEffect(() => {
    const elements = key
      .split(",")
      .map((id) => document.getElementById(id))
      .filter((e): e is HTMLElement => e != null);
    const visibleItems = new Set<string>();
    const observer = new IntersectionObserver(
      (arrivals) => {
        for (const e of arrivals) {
          if (e.isIntersecting) visibleItems.add(e.target.id);
          else visibleItems.delete(e.target.id);
        }
        const first = elements.find((el) => visibleItems.has(el.id));
        if (first) setActiveId(first.id);
      },
      { rootMargin: "-80px 0px -55% 0px" },
    );
    elements.forEach((el) => observer.observe(el));
    return () => observer.disconnect();
  }, [key]);
  return active;
}
