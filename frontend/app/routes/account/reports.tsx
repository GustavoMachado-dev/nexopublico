import { Form, Link } from "react-router";
import type { Route } from "./+types/reports";
import { SubmitButton, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/account.server";
import { instant } from "~/lib/format";
import type { ReportSummary } from "~/types/account";

/* AI reports saved to the account: list and deletion. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<ReportSummary[]>("/relatorios", { sessao: token });
  return { reports: r.ok ? r.data : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  const r = await callAccount("/relatorios/excluir", { sessao: token, id: Number(field(f, "id")) });
  return r.ok ? { notice: "Relatório excluído." } : { error: problemMessage(r.problem) };
}

export default function SavedReports({ loaderData, actionData }: Route.ComponentProps) {
  const { reports: reports } = loaderData;
  return (
    <>
      <PageMeta title="Relatórios salvos" index={false} />
      {actionData?.notice && <AccountMessage tone="warning">{actionData.notice}</AccountMessage>}
      {actionData?.error && <AccountMessage tone="error">{actionData.error}</AccountMessage>}
      <Section
        title="Relatórios salvos"
        actions={
          <Link to="/relatorios" reloadDocument className="btn-primary">
            Novo relatório
          </Link>
        }
      >
        {reports == null ? (
          <AccountMessage tone="error">Não foi possível carregar os relatórios agora. Tente de novo em instantes.</AccountMessage>
        ) : reports.length === 0 ? (
          <p className="muted text-sm">Nenhum relatório salvo.</p>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-700">
            {reports.map((r) => (
              <li key={r.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <Link to={`/conta/relatorios/${r.id}`} className="link line-clamp-2 font-medium">
                    {r.titulo}
                  </Link>
                  <div className="muted mt-0.5 text-xs tabular-nums">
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

export { ErrorBoundary } from "~/lib/route";
