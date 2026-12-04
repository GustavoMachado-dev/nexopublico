/**
 * Inline SVG icons (24×24 grid, stroke in currentColor), so they follow the text color and the theme.
 *
 * @module ~/components/icons
 * @layer presentation
 */
import type { SVGProps } from "react";

/** Stroke icons (24×24, Lucide style), decorative by default. */
function Icon({ children, className = "", ...props }: SVGProps<SVGSVGElement>) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      {...props}
      className={`size-4 shrink-0 ${className}`}
    >
      {children}
    </svg>
  );
}

type P = SVGProps<SVGSVGElement>;

/** Icon: magnifying glass (search). */
export const IconSearch = (p: P) => (
  <Icon {...p}>
    <circle cx="11" cy="11" r="7" />
    <path d="m20 20-3.5-3.5" />
  </Icon>
);

/** Icon: sun (light theme). */
export const IconSun = (p: P) => (
  <Icon {...p}>
    <circle cx="12" cy="12" r="4" />
    <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
  </Icon>
);

/** Icon: moon (dark theme). */
export const IconMoon = (p: P) => (
  <Icon {...p}>
    <path d="M20.5 14.1A8.5 8.5 0 1 1 9.9 3.5a6.6 6.6 0 0 0 10.6 10.6Z" />
  </Icon>
);

/** Icon: "i" in a circle (information, how it is calculated). */
export const IconInfo = (p: P) => (
  <Icon {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 16v-4.5M12 8h.01" />
  </Icon>
);

/** Icon: exclamation in a triangle (warning). */
export const IconAlert = (p: P) => (
  <Icon {...p}>
    <path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z" />
    <path d="M12 9v4M12 17h.01" />
  </Icon>
);

/** Icon: arrow leaving a box (external link). */
export const IconExternal = (p: P) => (
  <Icon {...p}>
    <path d="M15 3h6v6M10 14 21 3M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6" />
  </Icon>
);

/** Icon: two overlapping sheets (copy). */
export const IconCopy = (p: P) => (
  <Icon {...p}>
    <rect x="9" y="9" width="12" height="12" rx="2" />
    <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
  </Icon>
);

/** Feed (RSS/Atom): a dot and two arcs. */
export const IconFeed = (p: P) => (
  <Icon {...p}>
    <path d="M4 11a9 9 0 0 1 9 9M4 4a16 16 0 0 1 16 16" />
    <circle cx="5" cy="19" r="1" />
  </Icon>
);

/** Icon: arrow into a tray (download). */
export const IconDownload = (p: P) => (
  <Icon {...p}>
    <path d="M12 3v12M7 10l5 5 5-5M5 21h14" />
  </Icon>
);

/** Icon: X (close). */
export const IconClose = (p: P) => (
  <Icon {...p}>
    <path d="M18 6 6 18M6 6l12 12" />
  </Icon>
);

/** Icon: three horizontal lines (menu). */
export const IconMenu = (p: P) => (
  <Icon {...p}>
    <path d="M4 6h16M4 12h16M4 18h16" />
  </Icon>
);

/** Icon: right arrow (go to). */
export const IconArrow = (p: P) => (
  <Icon {...p}>
    <path d="M5 12h14M13 6l6 6-6 6" />
  </Icon>
);

/** Icon: left arrow (back). */
export const IconBack = (p: P) => (
  <Icon {...p}>
    <path d="M19 12H5M11 18l-6-6 6-6" />
  </Icon>
);

/** Icon: sort arrows, with the active direction emphasized. */
export const IconSort = (p: P & { sortDirection?: "asc" | "desc" | null }) => {
  const { sortDirection: direction, ...rest } = p;

  return (
    <Icon {...rest}>
      {direction === "asc" ? (
        <path d="m7 14 5-5 5 5" />
      ) : direction === "desc" ? (
        <path d="m7 10 5 5 5-5" />
      ) : (
        <path d="m8 9 4-4 4 4M8 15l4 4 4-4" />
      )}
    </Icon>
  );
};

/** Icon: four squares (grid view). */
export const IconGrid = (p: P) => (
  <Icon {...p}>
    <rect x="3" y="3" width="7" height="7" rx="1" />
    <rect x="14" y="3" width="7" height="7" rx="1" />
    <rect x="3" y="14" width="7" height="7" rx="1" />
    <rect x="14" y="14" width="7" height="7" rx="1" />
  </Icon>
);

/** Icon: lines (list view). */
export const IconList = (p: P) => (
  <Icon {...p}>
    <path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01" />
  </Icon>
);

/** Icon: funnel (filters). */
export const IconFilter = (p: P) => (
  <Icon {...p}>
    <path d="M22 3H2l8 9.5V19l4 2v-8.5L22 3Z" />
  </Icon>
);

/** Icon: sheet with lines (document, report). */
export const IconDocument = (p: P) => (
  <Icon {...p}>
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6Z" />
    <path d="M14 2v6h6M8 13h8M8 17h5" />
  </Icon>
);

/** Icon of the legislative proposals section (the document icon). */
export const IconProposals = IconDocument;

/** Icon: clock (time, waiting). */
export const IconClock = (p: P) => (
  <Icon {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 7v5l3 2" />
  </Icon>
);

/** Icon: bookmark (follow, saved). */
export const IconBookmark = (p: P) => (
  <Icon {...p}>
    <path d="M19 21l-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2Z" />
  </Icon>
);

// ---------------------------------------------------------------- sections and tabs

/** Icon of the deputies section: people. */
export const IconDeputies = (p: P) => (
  <Icon {...p}>
    <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
    <circle cx="9" cy="7" r="4" />
    <path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75" />
  </Icon>
);

/** Icon of the spending section: banknote. */
export const IconSpending = (p: P) => (
  <Icon {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M15 9.4A3 3 0 0 0 12.2 8C10.4 8 9 8.9 9 10.1c0 2.9 6 1.3 6 4 0 1.1-1.3 1.9-3.1 1.9A3.2 3.2 0 0 1 9 14.6M12 6v2M12 16v2" />
  </Icon>
);

/** Icon of the voting events section: ballot box. */
export const IconVotingEvents = (p: P) => (
  <Icon {...p}>
    <path d="M4 13h16v7a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1Z" />
    <path d="M8 13V4.5A1.5 1.5 0 0 1 9.5 3h5A1.5 1.5 0 0 1 16 4.5V13" />
    <path d="m10 8.5 1.5 1.5L14.5 7" />
  </Icon>
);

/** Icon of the parties section: flag. */
export const IconParties = (p: P) => (
  <Icon {...p}>
    <path d="M4 22V3" />
    <path d="M4 4h13l-2.5 4.5L17 13H4" />
  </Icon>
);

/** Icon of the agenda section: calendar. */
export const IconAgenda = (p: P) => (
  <Icon {...p}>
    <rect x="3" y="4" width="18" height="18" rx="2" />
    <path d="M16 2v4M8 2v4M3 10h18M8 14h.01M12 14h.01M16 14h.01M8 18h.01M12 18h.01" />
  </Icon>
);

/** Icon of the analyses section: chart. */
export const IconAnalyses = (p: P) => (
  <Icon {...p}>
    <path d="M3 3v18h18" />
    <path d="m7 15 4-4 3 3 6-7" />
  </Icon>
);

/** Icon of the activity tab: pulse line. */
export const IconActivity = (p: P) => (
  <Icon {...p}>
    <rect x="9" y="2" width="6" height="12" rx="3" />
    <path d="M19 10v1a7 7 0 0 1-14 0v-1M12 18v4M8 22h8" />
  </Icon>
);

/** Icon of the trajectory tab: path with stops. */
export const IconTrajectory = (p: P) => (
  <Icon {...p}>
    <circle cx="6" cy="19" r="2.5" />
    <circle cx="18" cy="5" r="2.5" />
    <path d="M8.5 19h8a3.5 3.5 0 0 0 0-7h-9a3.5 3.5 0 0 1 0-7h8" />
  </Icon>
);

/** Voting proximity: connected dots. */
export const IconNetwork = (p: P) => (
  <Icon {...p}>
    <circle cx="5" cy="6" r="2.5" />
    <circle cx="19" cy="6" r="2.5" />
    <circle cx="12" cy="18" r="2.5" />
    <path d="M7.5 6h9M6.3 8.2l4.4 7.6M17.7 8.2l-4.4 7.6" />
  </Icon>
);

/** Parliamentary front overlap: layers. */
export const IconLayers = (p: P) => (
  <Icon {...p}>
    <path d="m12 2 10 5-10 5L2 7l10-5Z" />
    <path d="m2 12 10 5 10-5M2 17l10 5 10-5" />
  </Icon>
);

/** Proposal-processing bottlenecks: hourglass. */
export const IconHourglass = (p: P) => (
  <Icon {...p}>
    <path d="M6 2h12M6 22h12M7 2v4a5 5 0 0 0 10 0V2M7 22v-4a5 5 0 0 1 10 0v4" />
  </Icon>
);

// ---------------------------------------------------------------- controls

/** Icon: chevron pointing down, left or right (expand, previous, next). */
export const IconChevron = (p: P & { side?: "down" | "left" | "right" }) => {
  const { side: side = "down", ...rest } = p;
  const d = { down: "m6 9 6 6 6-6", left: "m15 18-6-6 6-6", right: "m9 18 6-6-6-6" }[side];

  return (
    <Icon {...rest}>
      <path d={d} />
    </Icon>
  );
};

/** Icon: check mark (done, copied). */
export const IconOk = (p: P) => (
  <Icon {...p}>
    <path d="M20 6 9 17l-5-5" />
  </Icon>
);

/** Sign out (door with an outward arrow). */
export const IconSignOut = (p: P) => (
  <Icon {...p}>
    <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
    <path d="m16 17 5-5-5-5M21 12H9" />
  </Icon>
);

/** Suppliers (shop). */
export const IconSuppliers = (p: P) => (
  <Icon {...p}>
    <path d="M3 9 4.5 4h15L21 9" />
    <path d="M3 9h18v1.5a3 3 0 0 1-6 0 3 3 0 0 1-6 0 3 3 0 0 1-6 0Z" />
    <path d="M5 13v8h14v-8M10 21v-5h4v5" />
  </Icon>
);

/** Icon: plus sign (add). */
export const IconPlus = (p: P) => (
  <Icon {...p}>
    <circle cx="5" cy="12" r="1" />
    <circle cx="12" cy="12" r="1" />
    <circle cx="19" cy="12" r="1" />
  </Icon>
);

/** Icon: two columns (compare). */
export const IconCompare = (p: P) => (
  <Icon {...p}>
    <path d="M16 3h5v5M21 3l-7 7M8 21H3v-5M3 21l7-7" />
  </Icon>
);

/** List order (bars with an arrow), for the button that reverses the sort order. */
export const IconDirection = (p: P & { sortDirection: "asc" | "desc" }) => {
  const { sortDirection: direction, ...rest } = p;

  return (
    <Icon {...rest}>
      {direction === "asc" ? <path d="M3 8h8M3 12h6M3 16h4M17 20V4M13 8l4-4 4 4" /> : <path d="M3 8h4M3 12h6M3 16h8M17 4v16M13 16l4 4 4-4" />}
    </Icon>
  );
};

/** Icon: funnel with an X (clear filters). */
export const IconClearFilters = (p: P) => (
  <Icon {...p}>
    <path d="M13.5 13 22 3H2l8 9.5V19l4 2v-5" />
    <path d="m17 15 5 5M22 15l-5 5" />
  </Icon>
);

/** Icon: GitHub logo (repository link). */
export const IconGithub = (p: P) => (
  <Icon {...p}>
    <path d="M9 19c-4.3 1.4-4.3-2.5-6-3m12 5v-3.5c0-1 .1-1.4-.5-2 2.8-.3 5.5-1.4 5.5-6a4.6 4.6 0 0 0-1.3-3.2 4.2 4.2 0 0 0-.1-3.2s-1.1-.3-3.5 1.3a12.3 12.3 0 0 0-6.2 0C6.5 2.8 5.4 3.1 5.4 3.1a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 4 9.5c0 4.6 2.7 5.7 5.5 6-.6.6-.6 1.2-.5 2V21" />
  </Icon>
);

/** Icon: person in a circle (account). */
export const IconAccount = (p: P) => (
  <Icon {...p}>
    <circle cx="12" cy="8" r="4" />
    <path d="M4 21a8 8 0 0 1 16 0" />
  </Icon>
);

/** Icon: shield (privacy, security). */
export const IconShield = (p: P) => (
  <Icon {...p}>
    <path d="M12 3 4 6v6c0 5 3.5 8 8 9 4.5-1 8-4 8-9V6z" />
  </Icon>
);

/** Icon: bell (alerts). */
export const IconBell = (p: P) => (
  <Icon {...p}>
    <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
    <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
  </Icon>
);

/** Icon: key (API key). */
export const IconKey = (p: P) => (
  <Icon {...p}>
    <path d="M2.586 17.414A2 2 0 0 0 2 18.828V21a1 1 0 0 0 1 1h3a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h1a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1h.172a2 2 0 0 0 1.414-.586l.814-.814a6.5 6.5 0 1 0-4-4z" />
    <circle cx="16.5" cy="7.5" r=".5" fill="currentColor" />
  </Icon>
);

export const IconSpark = (p: P) => (
  <Icon {...p}>
    <path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z" />
    <path d="M19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z" />
  </Icon>
);

export const IconInstitution = (p: P) => (
  <Icon {...p}>
    <path d="M3 21h18M4 10h16M12 3 4 7v3h16V7z" />
    <path d="M6 10v8M10 10v8M14 10v8M18 10v8M4 18h16" />
  </Icon>
);

/** Icon: cylinder (database, downloadable data). */
export const IconDatabase = (p: P) => (
  <Icon {...p}>
    <ellipse cx="12" cy="5" rx="8" ry="3" />
    <path d="M4 5v14c0 1.7 3.6 3 8 3s8-1.3 8-3V5" />
    <path d="M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3" />
  </Icon>
);

/** Icon: angle brackets (API, embed code). */
export const IconCode = (p: P) => (
  <Icon {...p}>
    <path d="m16 18 6-6-6-6M8 6l-6 6 6 6" />
  </Icon>
);

/** Icon: monitor (embedded chart). */
export const IconScreen = (p: P) => (
  <Icon {...p}>
    <rect x="2" y="3" width="20" height="14" rx="2" />
    <path d="M8 21h8M12 17v4" />
  </Icon>
);

/** Icon: LinkedIn logo (share). */
export const IconLinkedin = (p: P) => (
  <Icon {...p}>
    <path d="M16 8a6 6 0 0 1 6 6v7h-4v-7a2 2 0 0 0-4 0v7h-4v-7a6 6 0 0 1 6-6z" />
    <rect x="2" y="9" width="4" height="12" />
    <circle cx="4" cy="4" r="2" />
  </Icon>
);
