import { Form } from "react-router";
import type { Route } from "./+types/chaves";
import { BotaoEnviar, CampoConta, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao } from "~/components/ui";
import { campo, chamarConta, exigirMesmaOrigem, exigirUsuario, lerFormulario, mensagemDoProblema } from "~/lib/conta.server";
import { config } from "~/lib/config.server";
import { instante } from "~/lib/formato";
import type { ChaveApiConta } from "~/types/conta";

/*
 * Chaves de API pessoais (docs/spec-contas-ia-infra.md, C3). A chave nova aparece uma única vez, na resposta da
 * action; o servidor do site não a guarda.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<ChaveApiConta[]>("/chaves", { sessao: token });
  return { chaves: r.ok ? r.dados : null, api: config.apiPublica };
}

export async function action({ request }: Route.ActionArgs) {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  if (campo(f, "intencao") === "revogar") {
    const r = await chamarConta("/chaves/revogar", { sessao: token, id: Number(campo(f, "id")) });
    return r.ok ? { aviso: "Chave revogada." } : { erro: mensagemDoProblema(r.problema) };
  }
  const r = await chamarConta<{ chave: string }>("/chaves/criar", { sessao: token, nome: campo(f, "nome") });
  return r.ok ? { nova: r.dados.chave } : { erro: mensagemDoProblema(r.problema) };
}

export default function Chaves({ loaderData, actionData }: Route.ComponentProps) {
  const { chaves, api } = loaderData;
  const nova = actionData && "nova" in actionData ? actionData.nova : undefined;
  return (
    <>
      <MetaPagina titulo="Chaves de API" indexar={false} />
      {actionData && "aviso" in actionData && <MensagemConta tom="aviso">{actionData.aviso}</MensagemConta>}
      {actionData && "erro" in actionData && <MensagemConta tom="erro">{actionData.erro}</MensagemConta>}

      {nova && (
        <Secao titulo="Chave criada">
          <MensagemConta tom="aviso">Copie a chave agora. Ela não será mostrada de novo.</MensagemConta>
          <input readOnly value={nova} onFocus={(e) => e.currentTarget.select()} className="campo mt-3 w-full font-mono text-xs" aria-label="Chave de API" />
          <p className="suave mt-3 text-sm">
            Envie a chave no cabeçalho <code>X-Nexo-Chave</code>:
          </p>
          <pre className="mt-1 overflow-x-auto rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            curl -H "X-Nexo-Chave: {nova.slice(0, 11)}…" {api}/api/deputados
          </pre>
        </Secao>
      )}

      <Secao titulo="Chaves de API" descricao="Com uma chave, as consultas à API contam num limite próprio, e não no limite do endereço IP.">
        {chaves == null ? (
          <MensagemConta tom="erro">Não foi possível carregar as chaves agora. Tente de novo em instantes.</MensagemConta>
        ) : (
          <>
            {chaves.length === 0 ? (
              <p className="suave text-sm">Nenhuma chave ativa.</p>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                {chaves.map((c) => (
                  <li key={c.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="font-medium">{c.nome}</div>
                      <div className="suave mt-0.5 text-xs tabular-nums">
                        <code>{c.prefixo}…</code> · criada em {instante(c.criadaEm)} · {c.ultimoUso ? `último uso em ${instante(c.ultimoUso)}` : "sem uso"}
                      </div>
                    </div>
                    <Form method="post">
                      <input type="hidden" name="intencao" value="revogar" />
                      <input type="hidden" name="id" value={c.id} />
                      <BotaoEnviar perigo>Revogar</BotaoEnviar>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
            <Form method="post" className="mt-5 flex flex-wrap items-end gap-3">
              <div className="w-64 max-w-full">
                <CampoConta name="nome" rotulo="Nome da chave" type="text" maxLength={60} placeholder="Ex.: script de pesquisa" autoComplete="off" />
              </div>
              <BotaoEnviar>Criar chave</BotaoEnviar>
            </Form>
          </>
        )}
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
