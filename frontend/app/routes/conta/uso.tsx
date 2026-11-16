import { Link } from "react-router";
import type { Route } from "./+types/uso";
import { PageMeta } from "~/components/compartilhamento";
import { AccountMessage } from "~/components/conta";
import { SummaryNumber, Section } from "~/components/ui";
import { callAccount, requireUser } from "~/lib/conta.server";
import { number } from "~/lib/formato";
import type { KeyUsage, AccountUsage } from "~/types/conta";

/*
 * Usage panel for the account's API keys: requests per day over the last days (backend window). Queries without a
 * key count toward the IP limit and are not attributed to the account, so they do not appear here.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<AccountUsage>("/uso", { sessao: token });
  const usage = r.ok ? r.dados : null;
  // Day axis (ending today, UTC) computed on the server: avoids computing dates on the client (hydration).
  const days: string[] = [];
  if (usage) {
    const today = new Date();
    for (let i = usage.dias - 1; i >= 0; i--) {
      days.push(new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), today.getUTCDate() - i)).toISOString().slice(0, 10));
    }
  }
  return { uso: usage, dias: days };
}

/** "2026-11-14" → "14/11" (deterministic, no locale, so the server and the client produce the same text). */
const dayLabel = (iso: string) => {
  const [, m, d] = iso.split("-");
  return `${d}/${m}`;
};

/** One bar per day of the window; the height is proportional to the key's own peak. */
function Sparkline({ serie: series, dias: days, max }: { serie: KeyUsage["serie"]; dias: string[]; max: number }) {
  const byDay = new Map(series.map((s) => [s.dia, s.requisicoes]));
  return (
    <div className="flex h-16 items-end gap-px" aria-hidden="true">
      {days.map((day) => {
        const v = byDay.get(day) ?? 0;
        const height = v > 0 ? Math.max(6, (v / max) * 100) : 0;
        return (
          <div key={day} className="flex-1" title={`${dayLabel(day)}: ${number(v)} requisições`}>
            <div className="w-full rounded-t bg-destaque-500 dark:bg-destaque-400" style={{ height: `${height}%` }} />
          </div>
        );
      })}
    </div>
  );
}

export default function Usage({ loaderData }: Route.ComponentProps) {
  const { uso: usage, dias: days } = loaderData;

  if (usage == null) return <AccountMessage tom="erro">Não foi possível carregar o uso agora. Tente de novo em instantes.</AccountMessage>;

  if (usage.chaves.length === 0)
    return (
      <>
        <PageMeta titulo="Uso" indexar={false} />
        <Section titulo="Uso das chaves de API" descricao={`Requisições por dia, nos últimos ${usage.dias} dias.`}>
          <p className="suave text-sm">
            Nenhuma chave de API ativa.{" "}
            <Link to="/conta/chaves" className="link">
              Crie uma chave
            </Link>{" "}
            para acompanhar o uso aqui.
          </p>
        </Section>
      </>
    );

  return (
    <>
      <PageMeta titulo="Uso" indexar={false} />
      <Section
        titulo="Uso das chaves de API"
        descricao={`Requisições feitas com suas chaves, por dia, nos últimos ${usage.dias} dias. As consultas sem chave contam no limite do endereço IP e não aparecem aqui.`}
      >
        <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-3">
          <SummaryNumber rotulo={`Requisições (${usage.dias} dias)`} valor={number(usage.total)} />
          <SummaryNumber rotulo="Chaves ativas" valor={number(usage.chaves.length)} />
          <SummaryNumber rotulo="Média por dia" valor={number(Math.round(usage.total / usage.dias))} />
        </dl>
      </Section>

      <Section titulo="Por chave" descricao="Cada gráfico é escalado pelo próprio pico, indicado ao lado.">
        <ul className="space-y-4">
          {usage.chaves.map((c) => {
            const max = Math.max(1, ...c.serie.map((s) => s.requisicoes));
            return (
              <li key={c.id} className="cartao p-4">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <div className="min-w-0">
                    <div className="font-medium">{c.nome}</div>
                    <code className="suave text-xs">{c.prefixo}…</code>
                  </div>
                  <div className="text-sm tabular-nums">
                    <span className="font-semibold">{number(c.total)}</span> <span className="suave">requisições</span>
                  </div>
                </div>
                <div className="mt-3">
                  <Sparkline serie={c.serie} dias={days} max={max} />
                  <div className="suave mt-1 flex justify-between text-[11px] tabular-nums">
                    <span>{dayLabel(days[0])}</span>
                    <span>pico {number(max)}/dia</span>
                    <span>{dayLabel(days[days.length - 1])}</span>
                  </div>
                </div>
              </li>
            );
          })}
        </ul>
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
