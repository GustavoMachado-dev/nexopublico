import { useSyncExternalStore } from "react";

const nada = () => () => {};

/**
 * `false` no HTML do servidor e na hidratação; `true` depois, e já de início nas navegações seguintes.
 * Serve para trocar um controle nativo (que funciona sem JavaScript) pela versão customizada.
 */
export function useHidratado() {
  return useSyncExternalStore(
    nada,
    () => true,
    () => false,
  );
}
