import { Form, Link } from "react-router";
import type { Route } from "./+types/seguindo";
import { SubmitButton, AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { Section } from "~/components/ui";
import { field, callAccount, requireSameOrigin, requireUser, readForm, problemMessage } from "~/lib/conta.server";
import { instant } from "~/lib/formato";
import type { AlertFrequency, FollowedItem, Following } from "~/types/conta";

/* Followed items and the alert e-mail frequency. Forms work without JavaScript, like the rest of the account area. */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<Following>("/seguimentos", { sessao: token });
  return { seguindo: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const { token } = await requireUser(request);
  const f = await readForm(request);
  if (field(f, "intencao") === "frequencia") {
    const r = await callAccount("/frequencia", { sessao: token, frequencia: field(f, "frequencia") });
    return r.ok ? { aviso: "Preferência salva." } : { erro: problemMessage(r.problema) };
  }
  const r = await callAccount("/deixar-de-seguir", { sessao: token, tipo: field(f, "tipo"), alvo: field(f, "alvo") });
  return r.ok ? { aviso: "Item removido." } : { erro: problemMessage(r.problema) };
}

const FREQUENCIES: { valor: AlertFrequency; titulo: string; descricao: string }[] = [
  { valor: "DIARIA", titulo: "Diário", descricao: "Um e-mail por dia, quando houver novidade." },
  { valor: "SEMANAL", titulo: "Semanal", descricao: "Um resumo às segundas-feiras." },
  { valor: "NENHUMA", titulo: "Sem e-mails", descricao: "Os itens continuam salvos nesta página." },
];

const KINDS: Record<FollowedItem["tipo"], string> = { DEPUTADO: "Deputado", PROPOSICAO: "Proposição", TEMA: "Tema", PLENARIO: "Plenário" };

function link(i: FollowedItem): string {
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

export default function FollowingPage({ loaderData, actionData }: Route.ComponentProps) {
  const { seguindo: following } = loaderData;
  return (
    <>
      <PageMeta titulo="Seguindo" index={false} />
      {actionData?.aviso && <AccountMessage tone="aviso">{actionData.aviso}</AccountMessage>}
      {actionData?.erro && <AccountMessage tone="erro">{actionData.erro}</AccountMessage>}

      {following == null ? (
        <AccountMessage tone="erro">Não foi possível carregar os itens seguidos agora. Tente de novo em instantes.</AccountMessage>
      ) : (
        <>
          <Section titulo="E-mails de novidades">
            <Form method="post" className="flex flex-col gap-4">
              <input type="hidden" name="intencao" value="frequencia" />
              <fieldset className="grid gap-2 sm:grid-cols-3">
                <legend className="sr-only">Frequência</legend>
                {FREQUENCIES.map((f) => (
                  <label key={f.valor} className="cartao flex cursor-pointer items-start gap-2.5 p-3 text-sm has-[:checked]:border-destaque-400">
                    <input type="radio" name="frequencia" value={f.valor} defaultChecked={following.frequencia === f.valor} className="mt-0.5 accent-destaque-700" />
                    <span>
                      <span className="font-medium">{f.titulo}</span>
                      <span className="suave block text-xs">{f.descricao}</span>
                    </span>
                  </label>
                ))}
              </fieldset>
              <div>
                <SubmitButton>Salvar</SubmitButton>
              </div>
            </Form>
          </Section>

          <Section titulo="Itens seguidos">
            {following.itens.length === 0 ? (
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
                {following.itens.map((i) => (
                  <li key={`${i.tipo}:${i.alvo}`} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                    <div className="min-w-0 text-sm">
                      <div className="rotulo">{KINDS[i.tipo]}</div>
                      {i.nome ? (
                        <Link to={link(i)} className="link font-medium">
                          {i.nome}
                        </Link>
                      ) : (
                        <span className="suave">Item indisponível</span>
                      )}
                      <div className="suave mt-0.5 text-xs tabular-nums">Desde {instant(i.desde)}</div>
                    </div>
                    <Form method="post">
                      <input type="hidden" name="tipo" value={i.tipo} />
                      <input type="hidden" name="alvo" value={i.alvo} />
                      <SubmitButton danger>Deixar de seguir</SubmitButton>
                    </Form>
                  </li>
                ))}
              </ul>
            )}
          </Section>
        </>
      )}
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
