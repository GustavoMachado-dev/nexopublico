/**
 * Page summary: groups of headline numbers shown at the top of the detail pages.
 *
 * @module ~/components/summary
 * @layer presentation
 */
import { useEffect, useState } from "react";

/** Group of anchors in a page summary (title and the sections it points to). */
export type SummaryGroup = { title: string; items: { id: string; title: string }[] };

interface PageSummaryProps {
  groups: SummaryGroup[];
  shape: "row" | "column";
}

/**
 * Table of contents for a long page ("Nesta página"). "column": sticky beside the content, with the visible section
 * highlighted; "row": shortcuts side by side at the top, for narrow screens (only below xl). Without JavaScript,
 * the anchors still work.
 */
export function PageSummary({ groups, shape }: PageSummaryProps) {
  const active = useVisibleSection(shape === "column" ? groups.flatMap((g) => g.items.map((i) => i.id)) : []);
  if (shape === "row") {
    return (
      <nav aria-label="Nesta página" className="-mx-3 overflow-x-auto px-3 xl:hidden">
        <ul className="flex gap-2 pb-1">
          {groups
            .flatMap((g) => g.items)
            .map((i) => (
              <li key={i.id}>
                <a href={`#${i.id}`} className="chip whitespace-nowrap hover:border-brand-400">
                  {i.title}
                </a>
              </li>
            ))}
        </ul>
      </nav>
    );
  }

  return (
    <nav aria-label="Nesta página" className="sticky top-20 max-h-[calc(100dvh-6rem)] overflow-y-auto">
      <div className="label mb-3">Nesta página</div>
      <ol className="space-y-4 border-l border-slate-200 dark:border-slate-700">
        {groups.map((g) => (
          <li key={g.title}>
            <div className="mb-1 pl-4 text-xs font-semibold text-slate-900 dark:text-slate-100">{g.title}</div>
            <ul className="space-y-0.5">
              {g.items.map((i) => (
                <li key={i.id}>
                  <a
                    href={`#${i.id}`}
                    aria-current={active === i.id ? "location" : undefined}
                    className="-ml-px block border-l-2 border-transparent py-1 pl-4 text-sm text-slate-600 hover:border-slate-400 hover:text-slate-900 aria-[current]:border-brand-600 aria-[current]:font-medium aria-[current]:text-brand-800 dark:text-slate-400 dark:hover:text-slate-100 dark:aria-[current]:border-brand-400 dark:aria-[current]:text-brand-300"
                  >
                    {i.title}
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
