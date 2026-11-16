import { useLocation, useSearchParams } from "react-router";
import { withParameters, type Changes } from "./url";

/**
 * Link to the current page with changed search parameters. Uses the full path, because a link with only
 * "?..." in an index route would be resolved from the parent route.
 */
export function useLinkWithParameters() {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  return (changes: Changes) => pathname + withParameters(search, changes);
}
