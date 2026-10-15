import { useLocation, useSearchParams } from "react-router";
import { comParametros, type Mudancas } from "./url";

/**
 * Link para a página atual com parâmetros de busca alterados. Usa o caminho completo, porque um link só
 * com "?..." numa rota index seria resolvido a partir da rota pai.
 */
export function useLinkComParametros() {
  const [busca] = useSearchParams();
  const { pathname } = useLocation();
  return (mudancas: Mudancas) => pathname + comParametros(busca, mudancas);
}
