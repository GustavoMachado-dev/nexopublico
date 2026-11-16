import { data, Link } from "react-router";
import type { Route } from "./+types/relatorio";
import { PageMeta } from "~/components/compartilhamento";
import { ReportText } from "~/components/relatorio";
import { Section } from "~/components/ui";
import { callAccount, requireUser } from "~/lib/conta.server";
import { instant } from "~/lib/formato";
import { routeId } from "~/lib/url";
import type { SavedReport } from "~/types/conta";

/* A saved report: the text as it was generated, with the identification and appendix it already contains. */

export async function loader({ request, params }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<SavedReport>("/relatorios/abrir", { sessao: token, id: routeId(params.id) });
  if (!r.ok) throw data({ title: r.status === 404 ? "Relatório não encontrado" : "Não foi possível abrir o relatório" }, { status: r.status === 404 ? 404 : 502 });
  return { relatorio: r.dados };
}

export default function SavedReportPage({ loaderData }: Route.ComponentProps) {
  const r = loaderData.relatorio;
  const download = `data:text/markdown;charset=utf-8,${encodeURIComponent(r.texto)}`;
  return (
    <>
      <PageMeta titulo={r.titulo} index={false} />
      <Section
        titulo={r.titulo}
        descricao={`${instant(r.criadoEm)} · ${r.modelo}`}
        actions={
          <div className="flex flex-wrap gap-2 print:hidden">
            <a href={download} download={`relatorio-nexopublico-${r.id}.md`} className="botao text-xs">
              Markdown
            </a>
            <Link to="/conta/relatorios" className="botao text-xs">
              Todos os relatórios
            </Link>
          </div>
        }
      >
        <article>
          <ReportText markdown={r.texto} />
        </article>
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
