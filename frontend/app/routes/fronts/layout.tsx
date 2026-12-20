/**
 * Parliamentary fronts frame: the tabs between the list and the overlap analysis.
 *
 * @module ~/routes/fronts/layout
 * @layer presentation
 * @route /frentes
 */
import { Outlet, useLocation } from "react-router";
import { IconLayers, IconList } from "~/components/icons";
import { Tabs, PageTitle } from "~/components/ui";

export default function ParliamentaryFronts() {
  const { pathname } = useLocation();

  return (
    <>
      <PageTitle
        title="Frentes parlamentares"
        description="Grupos de deputados (e senadores) organizados em torno de um tema ou setor. Cada deputado pode participar de várias frentes."
      />
      <Tabs
        label="Seções de frentes"
        tabs={[
          { href: "/frentes", title: "Lista de frentes", icon: IconList, active: pathname === "/frentes" },
          {
            href: "/frentes/sobreposicao",
            title: "Sobreposição entre frentes",
            icon: IconLayers,
            active: pathname.startsWith("/frentes/sobreposicao"),
          },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
