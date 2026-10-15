import { Link } from "react-router";
import { Avatar } from "~/components/deputado";
import { Selo, ValorIndicador } from "~/components/ui";
import { moedaCompacta } from "~/lib/formato";
import type { DeputadoListagem } from "~/types/deputados";

export function CartaoDeputado({ d }: { d: DeputadoListagem }) {
  const m = d.metricas;
  return (
    <Link to={`/deputados/${d.id}`} className="cartao flex h-full flex-col p-4 transition hover:border-destaque-300 dark:hover:border-destaque-700">
      <div className="flex items-center gap-3">
        <Avatar nome={d.nome} urlFoto={d.urlFoto} />
        <div className="min-w-0">
          <div className="truncate font-semibold">{d.nome}</div>
          <div className="suave text-sm">
            {[d.partido, d.uf].filter(Boolean).join(" · ")}
            {d.situacao && d.situacao !== "Exercício" && (
              <span className="ml-1.5">
                <Selo>{d.situacao}</Selo>
              </span>
            )}
          </div>
        </div>
      </div>
      <dl className="mt-4 grid grid-cols-3 gap-2 text-center">
        <div>
          <dt className="suave text-[11px]">Gasto</dt>
          <dd className="text-sm font-semibold tabular-nums">{moedaCompacta(m.gasto)}</dd>
        </div>
        <div>
          <dt className="suave text-[11px]">Presença</dt>
          <dd className="text-sm font-semibold tabular-nums">
            <ValorIndicador indicador={m.presencaVotacoes} />
          </dd>
        </div>
        <div>
          <dt className="suave text-[11px]">Fidelidade</dt>
          <dd className="text-sm font-semibold tabular-nums">
            <ValorIndicador indicador={m.fidelidadePartidaria} />
          </dd>
        </div>
      </dl>
    </Link>
  );
}
