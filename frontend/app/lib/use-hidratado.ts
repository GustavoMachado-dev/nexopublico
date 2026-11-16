import { useSyncExternalStore } from "react";

const nothing = () => () => {};

/**
 * `false` no HTML do servidor e na hidratação; `true` depois, e já de início nas navegações seguintes.
 * Serve para trocar um controle nativo (que funciona sem JavaScript) pela versão customizada.
 */
export function useHydrated() {
  return useSyncExternalStore(
    nothing,
    () => true,
    () => false,
  );
}
