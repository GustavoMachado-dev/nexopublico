import { Outlet, useLocation } from "react-router";
import { IconLayers, IconList } from "~/components/icons";
import { Tabs, PageTitle } from "~/components/ui";

export default function ParliamentaryFronts() {
  const { pathname } = useLocation();
  return (
    <>
      <PageTitle
        titulo="Frentes parlamentares"
        descricao="Grupos de deputados (e senadores) organizados em torno de um tema ou setor. Cada deputado pode participar de várias frentes."
      />
      <Tabs
        tabs={[
          { href: "/frentes", titulo: "Lista de frentes", icone: IconList, ativa: pathname === "/frentes" },
          { href: "/frentes/sobreposicao", titulo: "Sobreposição entre frentes", icone: IconLayers, ativa: pathname.startsWith("/frentes/sobreposicao") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
