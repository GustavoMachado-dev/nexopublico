/**
 * Personal API keys (docs/spec-contas-ia-infra.md, C3). A new key appears only once, in the action response; the
 * site's server does not store it.
 *
 * @module ~/routes/account/keys
 * @layer presentation
 * @route /conta/chaves
 */
import { Form } from "react-router";
import type { Route } from "./+types/keys";
import { SubmitButton, AccountField, AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/account.server";
import { config } from "~/lib/config.server";
import { instant } from "~/lib/format";
import type { AccountApiKey } from "~/types/account";

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<AccountApiKey[]>("/chaves", { sessao: token });
  return { keys: r.ok ? r.data : null, api: config.publicApi };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  if (field(f, "intencao") === "revogar") {
    const r = await callAccount("/chaves/revogar", { sessao: token, id: Number(field(f, "id")) });
    return r.ok ? { notice: "Chave revogada." } : { error: problemMessage(r.problem) };
  }
  const r = await callAccount<{ chave: string }>("/chaves/criar", { sessao: token, nome: field(f, "nome") });
  return r.ok ? { created: r.data.chave } : { error: problemMessage(r.problem) };
}

export default function Keys({ loaderData, actionData }: Route.ComponentProps) {
  const { keys, api } = loaderData;
  const newOne = actionData && "created" in actionData ? actionData.created : undefined;

  return (
    <>
      <PageMeta title="Chaves de API" index={false} />
      {actionData && "notice" in actionData && <AccountMessage tone="warning">{actionData.notice}</AccountMessage>}
      {actionData && "error" in actionData && <AccountMessage tone="error">{actionData.error}</AccountMessage>}

      {newOne && (
        <Section title="Chave criada">
          <AccountMessage tone="warning">Copie a chave agora. Ela não será mostrada de novo.</AccountMessage>
          <input
            readOnly
            value={newOne}
            onFocus={(e) => e.currentTarget.select()}
            className="field mt-3 w-full font-mono text-xs"
            aria-label="Chave de API"
          />
          <p className="muted mt-3 text-sm">
            Envie a chave no cabeçalho <code>X-Nexo-Chave</code>:
          </p>
          <pre className="mt-1 overflow-x-auto rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            curl -H "X-Nexo-Chave: {newOne.slice(0, 11)}…" {api}/api/deputados
          </pre>
        </Section>
      )}

      <Section title="Chaves de API" description="Com uma chave, as consultas à API contam num limite próprio, e não no limite do endereço IP.">
        {keys == null ? (
          <AccountMessage tone="error">Não foi possível carregar as chaves agora. Tente de novo em instantes.</AccountMessage>
        ) : (
          <>
            {keys.length === 0 ? (
              <p className="muted text-sm">Nenhuma chave ativa.</p>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                {keys.map((c) => (
                  <li key={c.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="font-medium">{c.nome}</div>
                      <div className="muted mt-0.5 text-xs tabular-nums">
                        <code>{c.prefixo}…</code> · criada em {instant(c.criadaEm)} ·{" "}
                        {c.ultimoUso ? `último uso em ${instant(c.ultimoUso)}` : "sem uso"}
                      </div>
                    </div>
                    <Form method="post">
                      <input type="hidden" name="intencao" value="revogar" />
                      <input type="hidden" name="id" value={c.id} />
                      <SubmitButton danger label={`Revogar a chave ${c.nome}`}>
                        Revogar
                      </SubmitButton>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
            <Form method="post" className="mt-5 flex flex-wrap items-end gap-3">
              <div className="w-64 max-w-full">
                <AccountField name="nome" label="Nome da chave" type="text" maxLength={60} placeholder="Ex.: script de pesquisa" autoComplete="off" />
              </div>
              <SubmitButton>Criar chave</SubmitButton>
            </Form>
          </>
        )}
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
