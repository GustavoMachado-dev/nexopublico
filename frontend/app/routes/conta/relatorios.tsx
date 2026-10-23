import { Form, Link } from "react-router";
import type { Route } from "./+types/relatorios";
import { BotaoEnviar, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao } from "~/components/ui";
import { campo, chamarConta, exigirMesmaOrigem, exigirUsuario, lerFormulario, mensagemDoProblema } from "~/lib/conta.server";
import { instante } from "~/lib/formato";
import type { RelatorioResumo } from "~/types/conta";

/* Relatórios com IA salvos na conta: lista e exclusão. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<RelatorioResumo[]>("/relatorios", { sessao: token });
  return { relatorios: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  const r = await chamarConta("/relatorios/excluir", { sessao: token, id: Number(campo(f, "id")) });
  return r.ok ? { aviso: "Relatório excluído." } : { erro: mensagemDoProblema(r.problema) };
}

export default function RelatoriosSalvos({ loaderData, actionData }: Route.ComponentProps) {
  const { relatorios } = loaderData;
  return (
    <>
      <MetaPagina titulo="Relatórios salvos" indexar={false} />
      {actionData?.aviso && <MensagemConta tom="aviso">{actionData.aviso}</MensagemConta>}
      {actionData?.erro && <MensagemConta tom="erro">{actionData.erro}</MensagemConta>}
      <Secao
        titulo="Relatórios salvos"
        acoes={
          <Link to="/relatorios" reloadDocument className="botao-primario">
            Novo relatório
          </Link>
        }
      >
        {relatorios == null ? (
          <MensagemConta tom="erro">Não foi possível carregar os relatórios agora. Tente de novo em instantes.</MensagemConta>
        ) : relatorios.length === 0 ? (
          <p className="suave text-sm">Nenhum relatório salvo.</p>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-800">
            {relatorios.map((r) => (
              <li key={r.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <Link to={`/conta/relatorios/${r.id}`} className="link line-clamp-2 font-medium">
                    {r.titulo}
                  </Link>
                  <div className="suave mt-0.5 text-xs tabular-nums">
                    {instante(r.criadoEm)} · {r.modelo}
                  </div>
                </div>
                <Form method="post">
                  <input type="hidden" name="id" value={r.id} />
                  <BotaoEnviar perigo>Excluir</BotaoEnviar>
                </Form>
              </li>
            ))}
          </ul>
        )}
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
