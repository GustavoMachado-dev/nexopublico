import { Form, Link } from "react-router";
import type { Route } from "./+types/relatorios";
import { SubmitButton, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/conta.server";
import { instant } from "~/lib/formato";
import type { ReportSummary } from "~/types/conta";

/* AI reports saved to the account: list and deletion. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<ReportSummary[]>("/relatorios", { sessao: token });
  return { relatorios: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const r = await callAccount("/relatorios/excluir", { sessao: token, id: Number(field(f, "id")) });
  return r.ok ? { aviso: "Relatório excluído." } : { erro: problemMessage(r.problema) };
}

export default function SavedReports({ loaderData, actionData }: Route.ComponentProps) {
  const { relatorios: reports } = loaderData;
  return (
    <>
      <PageMeta titulo="Relatórios salvos" index={false} />
      {actionData?.aviso && <AccountMessage tone="aviso">{actionData.aviso}</AccountMessage>}
      {actionData?.erro && <AccountMessage tone="erro">{actionData.erro}</AccountMessage>}
      <Section
        titulo="Relatórios salvos"
        actions={
          <Link to="/relatorios" reloadDocument className="botao-primario">
            Novo relatório
          </Link>
        }
      >
        {reports == null ? (
          <AccountMessage tone="erro">Não foi possível carregar os relatórios agora. Tente de novo em instantes.</AccountMessage>
        ) : reports.length === 0 ? (
          <p className="suave text-sm">Nenhum relatório salvo.</p>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-700">
            {reports.map((r) => (
              <li key={r.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <Link to={`/conta/relatorios/${r.id}`} className="link line-clamp-2 font-medium">
                    {r.titulo}
                  </Link>
                  <div className="suave mt-0.5 text-xs tabular-nums">
                    {instant(r.criadoEm)} · {r.modelo}
                  </div>
                </div>
                <Form method="post">
                  <input type="hidden" name="id" value={r.id} />
                  <SubmitButton danger>Excluir</SubmitButton>
                </Form>
              </li>
            ))}
          </ul>
        )}
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
