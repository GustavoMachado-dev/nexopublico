import { Form, Link } from "react-router";
import type { Route } from "./+types/seguindo";
import { BotaoEnviar, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao } from "~/components/ui";
import { campo, chamarConta, exigirMesmaOrigem, exigirUsuario, lerFormulario, mensagemDoProblema } from "~/lib/conta.server";
import { instante } from "~/lib/formato";
import type { FrequenciaAlertas, ItemSeguido, Seguindo } from "~/types/conta";

/* Itens seguidos e a frequência dos e-mails de alertas. Formulários sem JavaScript, como o resto da conta. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<Seguindo>("/seguimentos", { sessao: token });
  return { seguindo: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  if (campo(f, "intencao") === "frequencia") {
    const r = await chamarConta("/frequencia", { sessao: token, frequencia: campo(f, "frequencia") });
    return r.ok ? { aviso: "Preferência salva." } : { erro: mensagemDoProblema(r.problema) };
  }
  const r = await chamarConta("/deixar-de-seguir", { sessao: token, tipo: campo(f, "tipo"), alvo: campo(f, "alvo") });
  return r.ok ? { aviso: "Item removido." } : { erro: mensagemDoProblema(r.problema) };
}

const FREQUENCIAS: { valor: FrequenciaAlertas; titulo: string; descricao: string }[] = [
  { valor: "DIARIA", titulo: "Diário", descricao: "Um e-mail por dia, quando houver novidade." },
  { valor: "SEMANAL", titulo: "Semanal", descricao: "Um resumo às segundas-feiras." },
  { valor: "NENHUMA", titulo: "Sem e-mails", descricao: "Os itens continuam salvos nesta página." },
];

const TIPOS: Record<ItemSeguido["tipo"], string> = { DEPUTADO: "Deputado", PROPOSICAO: "Proposição", TEMA: "Tema", PLENARIO: "Plenário" };

function link(i: ItemSeguido): string {
  switch (i.tipo) {
    case "DEPUTADO":
      return `/deputados/${i.alvo}`;
    case "PROPOSICAO":
      return `/proposicoes/${i.alvo}`;
    case "TEMA":
      return `/proposicoes?tema=${i.alvo}`;
    case "PLENARIO":
      return "/votacoes?orgao=PLEN";
  }
}

export default function SeguindoPagina({ loaderData, actionData }: Route.ComponentProps) {
  const { seguindo } = loaderData;
  return (
    <>
      <MetaPagina titulo="Seguindo" indexar={false} />
      {actionData?.aviso && <MensagemConta tom="aviso">{actionData.aviso}</MensagemConta>}
      {actionData?.erro && <MensagemConta tom="erro">{actionData.erro}</MensagemConta>}

      {seguindo == null ? (
        <MensagemConta tom="erro">Não foi possível carregar os itens seguidos agora. Tente de novo em instantes.</MensagemConta>
      ) : (
        <>
          <Secao titulo="E-mails de novidades">
            <Form method="post" className="flex flex-col gap-4">
              <input type="hidden" name="intencao" value="frequencia" />
              <fieldset className="grid gap-2 sm:grid-cols-3">
                <legend className="sr-only">Frequência</legend>
                {FREQUENCIAS.map((f) => (
                  <label key={f.valor} className="cartao flex cursor-pointer items-start gap-2.5 p-3 text-sm has-[:checked]:border-destaque-400">
                    <input type="radio" name="frequencia" value={f.valor} defaultChecked={seguindo.frequencia === f.valor} className="mt-0.5 accent-destaque-700" />
                    <span>
                      <span className="font-medium">{f.titulo}</span>
                      <span className="suave block text-xs">{f.descricao}</span>
                    </span>
                  </label>
                ))}
              </fieldset>
              <div>
                <BotaoEnviar>Salvar</BotaoEnviar>
              </div>
            </Form>
          </Secao>

          <Secao titulo="Itens seguidos">
            {seguindo.itens.length === 0 ? (
              <p className="suave text-sm">
                Nenhum item seguido. Use o botão Seguir nas páginas de{" "}
                <Link to="/deputados" className="link">
                  deputados
                </Link>
                ,{" "}
                <Link to="/proposicoes" className="link">
                  proposições
                </Link>
                , temas e{" "}
                <Link to="/votacoes" className="link">
                  votações
                </Link>
                .
              </p>
            ) : (
              <ul className="divide-y divide-slate-200 dark:divide-slate-700">
                {seguindo.itens.map((i) => (
                  <li key={`${i.tipo}:${i.alvo}`} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="rotulo">{TIPOS[i.tipo]}</div>
                      {i.nome ? (
                        <Link to={link(i)} className="link font-medium">
                          {i.nome}
                        </Link>
                      ) : (
                        <span className="suave">Item indisponível</span>
                      )}
                      <div className="suave mt-0.5 text-xs tabular-nums">Desde {instante(i.desde)}</div>
                    </div>
                    <Form method="post">
                      <input type="hidden" name="tipo" value={i.tipo} />
                      <input type="hidden" name="alvo" value={i.alvo} />
                      <BotaoEnviar perigo>Deixar de seguir</BotaoEnviar>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
          </Secao>
        </>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
