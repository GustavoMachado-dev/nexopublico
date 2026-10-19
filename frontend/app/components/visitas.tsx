import { Link } from "react-router";
import { data, numero } from "~/lib/formato";
import type { PeriodoVisitas, Visitas } from "~/types/referencias";

/*
 * Contador de visitas. As unidades são definidas onde aparecem: "visita" é um navegador distinto num dia, e num
 * período maior é a soma dos dias (não o número de pessoas distintas, que o método não mede).
 */

const PERIODOS: { chave: keyof Omit<Visitas, "desde">; rotulo: string }[] = [
  { chave: "hoje", rotulo: "Hoje" },
  { chave: "semana", rotulo: "Semana corrente" },
  { chave: "mes", rotulo: "Mês corrente" },
  { chave: "ano", rotulo: "Ano corrente" },
  { chave: "total", rotulo: "Total" },
];

/** Uma linha no rodapé. */
export function ResumoVisitas({ visitas }: { visitas: Visitas }) {
  return (
    <Link to="/sobre#visitas" className="hover:underline">
      Visitas hoje: <span className="font-medium tabular-nums">{numero(visitas.hoje.visitas)}</span> · total:{" "}
      <span className="font-medium tabular-nums">{numero(visitas.total.visitas)}</span>
    </Link>
  );
}

/** Quadro completo com método e limitações, na página Sobre. */
export function QuadroVisitas({ visitas }: { visitas: Visitas }) {
  return (
    <div className="space-y-5">
      <table className="w-full max-w-2xl text-sm">
        <caption className="sr-only">Visitas e páginas vistas por período</caption>
        <thead>
          <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
            <th scope="col" className="py-2 font-medium">Período</th>
            <th scope="col" className="py-2 font-medium">Desde</th>
            <th scope="col" className="py-2 text-right font-medium">Visitas</th>
            <th scope="col" className="py-2 text-right font-medium">Páginas vistas</th>
            <th scope="col" className="py-2 text-right font-medium">Páginas por visita</th>
          </tr>
        </thead>
        <tbody>
          {PERIODOS.map(({ chave, rotulo }) => {
            const p: PeriodoVisitas = visitas[chave];
            return (
              <tr key={chave} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                <th scope="row" className="py-2 text-left font-medium">{rotulo}</th>
                <td className="suave py-2 tabular-nums">{chave === "hoje" ? "—" : data(p.inicio)}</td>
                <td className="py-2 text-right tabular-nums">{numero(p.visitas)}</td>
                <td className="py-2 text-right tabular-nums">{numero(p.paginas)}</td>
                <td className="py-2 text-right tabular-nums">{p.visitas ? (p.paginas / p.visitas).toLocaleString("pt-BR", { maximumFractionDigits: 1 }) : "—"}</td>
              </tr>
            );
          })}
        </tbody>
      </table>

      <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
        <div>
          <h3 className="font-semibold">Definições</h3>
          <dl className="suave mt-1 space-y-1">
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Visita: </dt>
              <dd className="inline">
                um navegador distinto num dia, contado uma vez qualquer que seja o número de páginas abertas. Num período maior que um dia,
                é a soma das visitas diárias: a mesma pessoa em dois dias conta duas vezes. O número de pessoas distintas no período não é
                medido.
              </dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Página vista: </dt>
              <dd className="inline">cada página servida pelo servidor do site, inclusive a navegação entre páginas.</dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Períodos: </dt>
              <dd className="inline">de calendário, no horário de Brasília; a semana começa na segunda-feira.</dd>
            </div>
          </dl>
        </div>
        <div>
          <h3 className="font-semibold">Método e limitações</h3>
          <ul className="suave mt-1 list-disc space-y-1 pl-5">
            <li>
              O navegador é reconhecido dentro do dia por SHA-256(sal + IP + User-Agent). O sal é aleatório, fica só na memória do
              servidor e é descartado à meia-noite. Nenhum IP é guardado, não há cookies, e visitas de dias diferentes não podem ser
              ligadas.
            </li>
            <li>Acessos automatizados conhecidos (robôs de busca, pré-visualização de links, ferramentas de linha de comando) não contam.</li>
            <li>
              Cada IP soma no máximo 30 visitas por dia (no IPv6, cada bloco /64). O teto existe porque a contagem pode ser inflada
              trocando o User-Agent a cada acesso; acima dele, as páginas ainda contam como páginas vistas.
            </li>
            <li>
              Tendem a aumentar a contagem: robôs que se apresentam como navegador comum, quem varia o User-Agent ou o IP para inflar a
              contagem (até o teto, por IP) e reinícios do servidor no meio do dia (o sal muda, e quem volta conta outra visita).
            </li>
            <li>
              Tendem a reduzi-la: navegadores diferentes atrás do mesmo IP com o mesmo User-Agent (redes corporativas) contam como um só;
              redes com muitos usuários num mesmo IP (empresas, universidades, operadoras móveis) param de somar visitas no teto; e páginas
              reabertas do cache do navegador não chegam ao servidor.
            </li>
            {visitas.desde && <li>Contagem iniciada em {data(visitas.desde)}.</li>}
          </ul>
        </div>
      </div>
    </div>
  );
}
