/**
 * Sequential green → yellow → red scale for heat maps and the state map, with a readable text color for each bin.
 *
 * @module ~/lib/colors
 * @layer shared
 */

/**
 * Heat scale for the heatmaps and the by-state map: green (lowest) → yellow → red (highest). Five bins for maps
 * with a binned legend; continuous OKLab interpolation for the heat tables. Red and green are confused by people
 * with red-green color blindness: that is why the value is always written in the cell or the tooltip.
 */
export const HEAT_BINS = [
  { background: "#1a9850", text: "#0f172a" },
  { background: "#91cf60", text: "#0f172a" },
  { background: "#fee08b", text: "#0f172a" },
  { background: "#fc8d59", text: "#0f172a" },
  { background: "#d73027", text: "#ffffff" },
] as const;

const GREEN = HEAT_BINS[0].background;
const YELLOW = HEAT_BINS[2].background;
/**
 * End of the continuous scale: a lighter red than the last bin, so the dark text keeps at least 4.5:1 over the whole
 * scale (white text on the orange stretch before the darkest red stayed near 3:1).
 */
const RED = "#e85a3a";

/** Color of t (0 to 1) on the green → yellow → red scale. */
export function heatColor(t: number): string {
  const v = Math.max(0, Math.min(1, t));
  return v <= 0.5
    ? `color-mix(in oklab, ${YELLOW} ${Math.round(v * 200)}%, ${GREEN})`
    : `color-mix(in oklab, ${RED} ${Math.round((v - 0.5) * 200)}%, ${YELLOW})`;
}

/** Text color on top of heatColor(t), for every t. */
export const HEAT_TEXT = "#0f172a";
