import { Outlet, useLocation } from "react-router";
import type { Route } from "./+types/analises";
import { ErroRota } from "~/components/estados";
import { Abas, TituloPagina } from "~/components/ui";

export default function Analises() {
  const { pathname } = useLocation();
  return (
    <>
      <TituloPagina
        titulo="Análises"
        descricao="Visões que cruzam os dados: quem vota com quem, quais frentes reúnem os mesmos deputados e onde os projetos param."
      />
      <Abas
        abas={[
          { href: "/analises", titulo: "Mapa de proximidade de voto", ativa: pathname === "/analises" },
          { href: "/analises/frentes", titulo: "Sobreposição de frentes", ativa: pathname.startsWith("/analises/frentes") },
          { href: "/analises/gargalos", titulo: "Gargalos da tramitação", ativa: pathname.startsWith("/analises/gargalos") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
