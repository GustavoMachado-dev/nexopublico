import { Link } from "react-router";
import type { Route } from "./+types/uso";
import { MetaPagina } from "~/components/compartilhamento";
import { MensagemConta } from "~/components/conta";
import { NumeroResumo, Secao } from "~/components/ui";
import { chamarConta, exigirUsuario } from "~/lib/conta.server";
import { numero } from "~/lib/formato";
import type { UsoChave, UsoConta } from "~/types/conta";

/*
 * Painel de uso das chaves de API da conta: requisições por dia, nos últimos dias (janela do backend). As
 * consultas sem chave contam no limite do IP e não são atribuídas à conta, por isso não aparecem aqui.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<UsoConta>("/uso", { sessao: token });
  const uso = r.ok ? r.dados : null;
  // Eixo de dias (terminando hoje, UTC) calculado no servidor: evita calcular datas no cliente (hidratação).
  const dias: string[] = [];
  if (uso) {
    const hoje = new Date();
    for (let i = uso.dias - 1; i >= 0; i--) {
      dias.push(new Date(Date.UTC(hoje.getUTCFullYear(), hoje.getUTCMonth(), hoje.getUTCDate() - i)).toISOString().slice(0, 10));
    }
  }
  return { uso, dias };
}

/** "2026-11-14" → "14/11" (determinístico, sem locale, para o mesmo texto no servidor e no cliente). */
const rotuloDia = (iso: string) => {
  const [, m, d] = iso.split("-");
  return `${d}/${m}`;
};

/** Barras por dia da janela; a altura é proporcional ao pico da própria chave. */
function Sparkline({ serie, dias, max }: { serie: UsoChave["serie"]; dias: string[]; max: number }) {
  const porDia = new Map(serie.map((s) => [s.dia, s.requisicoes]));
  return (
    <div className="flex h-16 items-end gap-px" aria-hidden="true">
      {dias.map((dia) => {
        const v = porDia.get(dia) ?? 0;
        const altura = v > 0 ? Math.max(6, (v / max) * 100) : 0;
        return (
          <div key={dia} className="flex-1" title={`${rotuloDia(dia)}: ${numero(v)} requisições`}>
            <div className="w-full rounded-t bg-destaque-500 dark:bg-destaque-400" style={{ height: `${altura}%` }} />
          </div>
        );
      })}
    </div>
  );
}

export default function Uso({ loaderData }: Route.ComponentProps) {
  const { uso, dias } = loaderData;

  if (uso == null) return <MensagemConta tom="erro">Não foi possível carregar o uso agora. Tente de novo em instantes.</MensagemConta>;

  if (uso.chaves.length === 0)
    return (
      <>
        <MetaPagina titulo="Uso" indexar={false} />
        <Secao titulo="Uso das chaves de API" descricao={`Requisições por dia, nos últimos ${uso.dias} dias.`}>
          <p className="suave text-sm">
            Nenhuma chave de API ativa.{" "}
            <Link to="/conta/chaves" className="link">
              Crie uma chave
            </Link>{" "}
            para acompanhar o uso aqui.
          </p>
        </Secao>
      </>
    );

  return (
    <>
      <MetaPagina titulo="Uso" indexar={false} />
      <Secao
        titulo="Uso das chaves de API"
        descricao={`Requisições feitas com suas chaves, por dia, nos últimos ${uso.dias} dias. As consultas sem chave contam no limite do endereço IP e não aparecem aqui.`}
      >
        <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-3">
          <NumeroResumo rotulo={`Requisições (${uso.dias} dias)`} valor={numero(uso.total)} />
          <NumeroResumo rotulo="Chaves ativas" valor={numero(uso.chaves.length)} />
          <NumeroResumo rotulo="Média por dia" valor={numero(Math.round(uso.total / uso.dias))} />
        </dl>
      </Secao>

      <Secao titulo="Por chave" descricao="Cada gráfico é escalado pelo próprio pico, indicado ao lado.">
        <ul className="space-y-4">
          {uso.chaves.map((c) => {
            const max = Math.max(1, ...c.serie.map((s) => s.requisicoes));
            return (
              <li key={c.id} className="cartao p-4">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <div className="min-w-0">
                    <div className="font-medium">{c.nome}</div>
                    <code className="suave text-xs">{c.prefixo}…</code>
                  </div>
                  <div className="text-sm tabular-nums">
                    <span className="font-semibold">{numero(c.total)}</span> <span className="suave">requisições</span>
                  </div>
                </div>
                <div className="mt-3">
                  <Sparkline serie={c.serie} dias={dias} max={max} />
                  <div className="suave mt-1 flex justify-between text-[11px] tabular-nums">
                    <span>{rotuloDia(dias[0])}</span>
                    <span>pico {numero(max)}/dia</span>
                    <span>{rotuloDia(dias[dias.length - 1])}</span>
                  </div>
                </div>
              </li>
            );
          })}
        </ul>
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
