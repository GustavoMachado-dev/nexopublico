/**
 * Hook that tells whether the page is hydrated (JavaScript running), for enhancements that need the browser.
 *
 * @module ~/lib/use-hydrated
 * @layer presentation
 */
import { useSyncExternalStore } from "react";

const nothing = () => () => {};

/**
 * `false` in the server HTML and during hydration; `true` afterwards, and right from the start on later navigations.
 * Used to swap a native control (which works without JavaScript) for the custom version.
 */
export function useHydrated() {
  return useSyncExternalStore(
    nothing,
    () => true,
    () => false,
  );
}
