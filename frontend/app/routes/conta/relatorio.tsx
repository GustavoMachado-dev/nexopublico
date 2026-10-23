import { data, Link } from "react-router";
import type { Route } from "./+types/relatorio";
import { MetaPagina } from "~/components/compartilhamento";
import { TextoRelatorio } from "~/components/relatorio";
import { Secao } from "~/components/ui";
import { chamarConta, exigirUsuario } from "~/lib/conta.server";
import { instante } from "~/lib/formato";
import { idDaRota } from "~/lib/url";
import type { RelatorioSalvo } from "~/types/conta";

/* Um relatório salvo: o texto como foi gerado, com a identificação e o apêndice que já vêm nele. */

export async function loader({ request, params }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<RelatorioSalvo>("/relatorios/abrir", { sessao: token, id: idDaRota(params.id) });
  if (!r.ok) throw data({ title: r.status === 404 ? "Relatório não encontrado" : "Não foi possível abrir o relatório" }, { status: r.status === 404 ? 404 : 502 });
  return { relatorio: r.dados };
}

export default function RelatorioSalvoPagina({ loaderData }: Route.ComponentProps) {
  const r = loaderData.relatorio;
  const baixar = `data:text/markdown;charset=utf-8,${encodeURIComponent(r.texto)}`;
  return (
    <>
      <MetaPagina titulo={r.titulo} indexar={false} />
      <Secao
        titulo={r.titulo}
        descricao={`${instante(r.criadoEm)} · ${r.modelo}`}
        acoes={
          <div className="flex flex-wrap gap-2 print:hidden">
            <a href={baixar} download={`relatorio-nexopublico-${r.id}.md`} className="botao text-xs">
              Markdown
            </a>
            <Link to="/conta/relatorios" className="botao text-xs">
              Todos os relatórios
            </Link>
          </div>
        }
      >
        <article>
          <TextoRelatorio markdown={r.texto} />
        </article>
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
