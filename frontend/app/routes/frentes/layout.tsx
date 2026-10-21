import { Outlet, useLocation } from "react-router";
import { IconeCamadas, IconeLista } from "~/components/icones";
import { Abas, TituloPagina } from "~/components/ui";

export default function Frentes() {
  const { pathname } = useLocation();
  return (
    <>
      <TituloPagina
        titulo="Frentes parlamentares"
        descricao="Grupos de deputados (e senadores) organizados em torno de um tema ou setor. Cada deputado pode participar de várias frentes."
      />
      <Abas
        abas={[
          { href: "/frentes", titulo: "Lista de frentes", icone: IconeLista, ativa: pathname === "/frentes" },
          { href: "/frentes/sobreposicao", titulo: "Sobreposição entre frentes", icone: IconeCamadas, ativa: pathname.startsWith("/frentes/sobreposicao") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
