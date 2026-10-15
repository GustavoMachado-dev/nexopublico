import type { SVGProps } from "react";

/** Ícones de traço (24×24, estilo Lucide), decorativos por padrão. */
function Icone({ children, className = "", ...props }: SVGProps<SVGSVGElement>) {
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

export const IconeBusca = (p: P) => (
  <Icone {...p}>
    <circle cx="11" cy="11" r="7" />
    <path d="m20 20-3.5-3.5" />
  </Icone>
);

export const IconeSol = (p: P) => (
  <Icone {...p}>
    <circle cx="12" cy="12" r="4" />
    <path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4" />
  </Icone>
);

export const IconeLua = (p: P) => (
  <Icone {...p}>
    <path d="M20.5 14.1A8.5 8.5 0 1 1 9.9 3.5a6.6 6.6 0 0 0 10.6 10.6Z" />
  </Icone>
);

export const IconeInfo = (p: P) => (
  <Icone {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 16v-4.5M12 8h.01" />
  </Icone>
);

export const IconeAlerta = (p: P) => (
  <Icone {...p}>
    <path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z" />
    <path d="M12 9v4M12 17h.01" />
  </Icone>
);

export const IconeExterno = (p: P) => (
  <Icone {...p}>
    <path d="M15 3h6v6M10 14 21 3M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6" />
  </Icone>
);

export const IconeCopiar = (p: P) => (
  <Icone {...p}>
    <rect x="9" y="9" width="12" height="12" rx="2" />
    <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
  </Icone>
);

export const IconeBaixar = (p: P) => (
  <Icone {...p}>
    <path d="M12 3v12M7 10l5 5 5-5M5 21h14" />
  </Icone>
);

export const IconeFechar = (p: P) => (
  <Icone {...p}>
    <path d="M18 6 6 18M6 6l12 12" />
  </Icone>
);

export const IconeMenu = (p: P) => (
  <Icone {...p}>
    <path d="M4 6h16M4 12h16M4 18h16" />
  </Icone>
);

export const IconeSeta = (p: P) => (
  <Icone {...p}>
    <path d="M5 12h14M13 6l6 6-6 6" />
  </Icone>
);

export const IconeVoltar = (p: P) => (
  <Icone {...p}>
    <path d="M19 12H5M11 18l-6-6 6-6" />
  </Icone>
);

export const IconeOrdem = (p: P & { direcao?: "asc" | "desc" | null }) => {
  const { direcao, ...resto } = p;
  return (
    <Icone {...resto}>
      {direcao === "asc" ? (
        <path d="m7 14 5-5 5 5" />
      ) : direcao === "desc" ? (
        <path d="m7 10 5 5 5-5" />
      ) : (
        <path d="m8 9 4-4 4 4M8 15l4 4 4-4" />
      )}
    </Icone>
  );
};

export const IconeGrade = (p: P) => (
  <Icone {...p}>
    <rect x="3" y="3" width="7" height="7" rx="1" />
    <rect x="14" y="3" width="7" height="7" rx="1" />
    <rect x="3" y="14" width="7" height="7" rx="1" />
    <rect x="14" y="14" width="7" height="7" rx="1" />
  </Icone>
);

export const IconeLista = (p: P) => (
  <Icone {...p}>
    <path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01" />
  </Icone>
);

export const IconeFiltro = (p: P) => (
  <Icone {...p}>
    <path d="M22 3H2l8 9.5V19l4 2v-8.5L22 3Z" />
  </Icone>
);

export const IconeDocumento = (p: P) => (
  <Icone {...p}>
    <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6Z" />
    <path d="M14 2v6h6M8 13h8M8 17h5" />
  </Icone>
);

export const IconeRelogio = (p: P) => (
  <Icone {...p}>
    <circle cx="12" cy="12" r="9" />
    <path d="M12 7v5l3 2" />
  </Icone>
);

export const IconeMarcador = (p: P) => (
  <Icone {...p}>
    <path d="M19 21l-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2Z" />
  </Icone>
);

export const IconeGithub = (p: P) => (
  <Icone {...p}>
    <path d="M9 19c-4.3 1.4-4.3-2.5-6-3m12 5v-3.5c0-1 .1-1.4-.5-2 2.8-.3 5.5-1.4 5.5-6a4.6 4.6 0 0 0-1.3-3.2 4.2 4.2 0 0 0-.1-3.2s-1.1-.3-3.5 1.3a12.3 12.3 0 0 0-6.2 0C6.5 2.8 5.4 3.1 5.4 3.1a4.2 4.2 0 0 0-.1 3.2A4.6 4.6 0 0 0 4 9.5c0 4.6 2.7 5.7 5.5 6-.6.6-.6 1.2-.5 2V21" />
  </Icone>
);

export const IconeLogo = (p: P) => (
  <svg viewBox="0 0 32 32" aria-hidden="true" className="size-7 shrink-0" {...p}>
    <rect width="32" height="32" rx="8" className="fill-destaque-700 dark:fill-destaque-500" />
    <g className="stroke-white dark:stroke-slate-950" strokeWidth="2.4" strokeLinecap="round" fill="none">
      <path d="M9 22V10l14 12V10" />
    </g>
    <circle cx="9" cy="10" r="2.2" className="fill-white dark:fill-slate-950" />
    <circle cx="23" cy="22" r="2.2" className="fill-white dark:fill-slate-950" />
  </svg>
);
