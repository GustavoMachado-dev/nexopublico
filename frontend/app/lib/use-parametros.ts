import { useLocation, useSearchParams } from "react-router";
import { withParameters, type Changes } from "./url";

/**
 * Link para a página atual com parâmetros de busca alterados. Usa o caminho completo, porque um link só
 * com "?..." numa rota index seria resolvido a partir da rota pai.
 */
export function useLinkWithParameters() {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  return (changes: Changes) => pathname + withParameters(search, changes);
}
