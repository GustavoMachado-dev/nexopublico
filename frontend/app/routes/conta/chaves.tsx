import { Form } from "react-router";
import type { Route } from "./+types/chaves";
import { SubmitButton, AccountField, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/conta.server";
import { config } from "~/lib/config.server";
import { instant } from "~/lib/formato";
import type { AccountApiKey } from "~/types/conta";

/*
 * Chaves de API pessoais (docs/spec-contas-ia-infra.md, C3). A chave nova aparece uma única vez, na resposta da
 * action; o servidor do site não a guarda.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<AccountApiKey[]>("/chaves", { sessao: token });
  return { chaves: r.ok ? r.dados : null, api: config.apiPublica };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  if (field(f, "intencao") === "revogar") {
    const r = await callAccount("/chaves/revogar", { sessao: token, id: Number(field(f, "id")) });
    return r.ok ? { aviso: "Chave revogada." } : { erro: problemMessage(r.problema) };
  }
  const r = await callAccount<{ chave: string }>("/chaves/criar", { sessao: token, nome: field(f, "nome") });
  return r.ok ? { nova: r.dados.chave } : { erro: problemMessage(r.problema) };
}

export default function Keys({ loaderData, actionData }: Route.ComponentProps) {
  const { chaves: keys, api } = loaderData;
  const newOne = actionData && "nova" in actionData ? actionData.nova : undefined;
  return (
    <>
      <PageMeta titulo="Chaves de API" indexar={false} />
      {actionData && "aviso" in actionData && <AccountMessage tom="aviso">{actionData.aviso}</AccountMessage>}
      {actionData && "erro" in actionData && <AccountMessage tom="erro">{actionData.erro}</AccountMessage>}

      {newOne && (
        <Section titulo="Chave criada">
          <AccountMessage tom="aviso">Copie a chave agora. Ela não será mostrada de novo.</AccountMessage>
          <input readOnly value={newOne} onFocus={(e) => e.currentTarget.select()} className="campo mt-3 w-full font-mono text-xs" aria-label="Chave de API" />
          <p className="suave mt-3 text-sm">
            Envie a chave no cabeçalho <code>X-Nexo-Chave</code>:
          </p>
          <pre className="mt-1 overflow-x-auto rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            curl -H "X-Nexo-Chave: {newOne.slice(0, 11)}…" {api}/api/deputados
          </pre>
        </Section>
      )}

      <Section titulo="Chaves de API" descricao="Com uma chave, as consultas à API contam num limite próprio, e não no limite do endereço IP.">
        {keys == null ? (
          <AccountMessage tom="erro">Não foi possível carregar as chaves agora. Tente de novo em instantes.</AccountMessage>
        ) : (
          <>
            {keys.length === 0 ? (
              <p className="suave text-sm">Nenhuma chave ativa.</p>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                {keys.map((c) => (
                  <li key={c.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="font-medium">{c.nome}</div>
                      <div className="suave mt-0.5 text-xs tabular-nums">
                        <code>{c.prefixo}…</code> · criada em {instant(c.criadaEm)} · {c.ultimoUso ? `último uso em ${instant(c.ultimoUso)}` : "sem uso"}
                      </div>
                    </div>
                    <Form method="post">
                      <input type="hidden" name="intencao" value="revogar" />
                      <input type="hidden" name="id" value={c.id} />
                      <SubmitButton perigo>Revogar</SubmitButton>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
            <Form method="post" className="mt-5 flex flex-wrap items-end gap-3">
              <div className="w-64 max-w-full">
                <AccountField name="nome" rotulo="Nome da chave" type="text" maxLength={60} placeholder="Ex.: script de pesquisa" autoComplete="off" />
              </div>
              <SubmitButton>Criar chave</SubmitButton>
            </Form>
          </>
        )}
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
