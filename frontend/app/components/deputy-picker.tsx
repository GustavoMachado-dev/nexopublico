/**
 * Field for picking a deputy by name, backed by the global search (deputies group only).
 *
 * @module ~/components/deputy-picker
 * @layer presentation
 */
import { useEffect, useId, useState } from "react";
import { useFetcher } from "react-router";
import type { loader as searchLoader } from "~/routes/search";
import { IconSearch } from "./icons";

interface DeputyPickerProps {
  onChoose: (id: number) => void;
  remove?: readonly number[];
  label?: string;
}

/** Field for picking a deputy by name (uses the global search, deputies group only). */
export function DeputyPicker({ onChoose, remove = [], label = "Adicionar deputado" }: DeputyPickerProps) {
  const fetcher = useFetcher<typeof searchLoader>();
  const id = useId();
  const [text, setText] = useState("");
  const query = text.trim();

  useEffect(() => {
    if (query.length < 2) return;
    const waitTime = setTimeout(() => fetcher.load(`/busca?q=${encodeURIComponent(query)}&limite=8`), 250);
    return () => clearTimeout(waitTime);
    // Only the query triggers the search (fetcher.load changes identity on every render).
  }, [query]);

  const search = fetcher.data?.search;
  const options = query.length >= 2 && search?.texto === query ? search.deputados.filter((d) => !remove.includes(Number(d.id))) : [];

  return (
    <div className="relative w-full max-w-sm">
      <label htmlFor={id} className="mb-1 block text-sm font-medium">
        {label}
      </label>
      <div className="relative">
        <IconSearch className="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-slate-400" />
        <input
          id={id}
          type="search"
          autoComplete="off"
          placeholder="Digite o nome"
          value={text}
          onChange={(e) => setText(e.target.value)}
          className="field w-full pl-9"
          aria-controls={`${id}-opcoes`}
        />
      </div>
      {query.length >= 2 && (
        <ul
          id={`${id}-opcoes`}
          className="absolute inset-x-0 top-full z-30 mt-1 max-h-72 overflow-y-auto rounded-xl border border-slate-200 bg-white py-1 shadow-lg dark:border-slate-700 dark:bg-slate-900"
        >
          {options.map((d) => (
            <li key={d.id}>
              <button
                type="button"
                className="block w-full px-3 py-1.5 text-left text-sm hover:bg-accent-50 dark:hover:bg-accent-950"
                onClick={() => {
                  setText("");
                  onChoose(Number(d.id));
                }}
              >
                {d.nome}
              </button>
            </li>
          ))}
          {options.length === 0 && (
            <li className="muted px-3 py-1.5 text-sm" role="status">
              {fetcher.state !== "idle" || search?.texto !== query ? "Buscando…" : "Nenhum deputado encontrado."}
            </li>
          )}
        </ul>
      )}
    </div>
  );
}
