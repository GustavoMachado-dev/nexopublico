/**
 * Analyses frame: the tabs of the analysis pages.
 *
 * @module ~/routes/analyses/layout
 * @layer presentation
 * @route /analises
 */
import { Outlet, useLocation } from "react-router";
import { IconAlert, IconHourglass, IconNetwork } from "~/components/icons";
import { Tabs, PageTitle } from "~/components/ui";

export default function Analyses() {
  const { pathname } = useLocation();

  return (
    <>
      <PageTitle
        title="Análises"
        description="Visões que cruzam os dados: quem vota com quem, onde os projetos param e quais gastos fogem do padrão. A sobreposição entre frentes fica em Frentes."
      />
      <Tabs
        label="Seções de análises"
        tabs={[
          { href: "/analises", title: "Mapa de proximidade de voto", icon: IconNetwork, active: pathname === "/analises" },
          { href: "/analises/gargalos", title: "Gargalos da tramitação", icon: IconHourglass, active: pathname.startsWith("/analises/gargalos") },
          { href: "/analises/outliers", title: "Valores incomuns", icon: IconAlert, active: pathname.startsWith("/analises/outliers") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
