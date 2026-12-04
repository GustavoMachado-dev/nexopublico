/**
 * Visit counter. The units are defined where they appear: a "visita" (visit) is a distinct browser on a given day,
 * and over a longer period it is the sum of the days (not the number of distinct people, which the method does not
 * measure).
 *
 * @module ~/components/visits
 * @layer presentation
 */
import { data, fraction, number } from "~/lib/format";
import { profileTitle, STATES } from "~/lib/profile";
import type { PublicGroup, VisitOrigins, VisitsPeriod, PublicStats, PublicUsage, Visits } from "~/types/references";

const PERIODS: { key: keyof Omit<Visits, "desde" | "origens">; label: string }[] = [
  { key: "hoje", label: "Hoje" },
  { key: "semana", label: "Semana corrente" },
  { key: "mes", label: "Mês corrente" },
  { key: "ano", label: "Ano corrente" },
  { key: "total", label: "Total" },
];

interface VisitsBoardProps {
  visits: Visits;
}

/** Full panel with method and limitations, on the Sobre (about) page. */
export function VisitsBoard({ visits }: VisitsBoardProps) {
  return (
    <div className="space-y-5">
      <table className="w-full max-w-2xl text-sm">
        <caption className="sr-only">Visitas e páginas vistas por período</caption>
        <thead>
          <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
            <th scope="col" className="py-2 font-medium">
              Período
            </th>
            <th scope="col" className="py-2 font-medium">
              Desde
            </th>
            <th scope="col" className="py-2 text-right font-medium">
              Visitas
            </th>
            <th scope="col" className="py-2 text-right font-medium">
              Páginas vistas
            </th>
            <th scope="col" className="py-2 text-right font-medium">
              Páginas por visita
            </th>
          </tr>
        </thead>
        <tbody>
          {PERIODS.map(({ key, label }) => {
            const p: VisitsPeriod = visits[key];
            return (
              <tr key={key} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                <th scope="row" className="py-2 text-left font-medium">
                  {label}
                </th>
                <td className="muted py-2 tabular-nums">{key === "hoje" ? "—" : data(p.inicio)}</td>
                <td className="py-2 text-right tabular-nums">{number(p.visitas)}</td>
                <td className="py-2 text-right tabular-nums">{number(p.paginas)}</td>
                <td className="py-2 text-right tabular-nums">
                  {p.visitas ? (p.paginas / p.visitas).toLocaleString("pt-BR", { maximumFractionDigits: 1 }) : "—"}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>

      <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
        <div>
          <h3 className="font-semibold">Definições</h3>
          <dl className="muted mt-1 space-y-1">
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Visita: </dt>
              <dd className="inline">
                um navegador distinto num dia, contado uma vez qualquer que seja o número de páginas abertas. Num período maior que um dia, é a soma
                das visitas diárias: a mesma pessoa em dois dias conta duas vezes. O número de pessoas distintas no período não é medido.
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
          <ul className="muted mt-1 list-disc space-y-1 pl-5">
            <li>A contagem é feita no servidor, sem cookies; visitas de dias diferentes não são associadas entre si.</li>
            <li>Acessos automatizados conhecidos (robôs de busca e pré-visualização de links) são excluídos.</li>
            <li>É uma estimativa: robôs não identificados podem aumentá-la, e vários navegadores numa mesma rede podem ser contados como um só.</li>
            {visits.desde && <li>Contagem iniciada em {data(visits.desde)}.</li>}
          </ul>
        </div>
      </div>
    </div>
  );
}

const FILE_LABELS: Record<string, string> = {
  imagem: "Imagem de prévia",
  sitemap: "Sitemap",
  feed: "Feed",
  download: "Download da base",
};

const DETAIL_LABELS: Record<string, string> = {
  whatsapp: "WhatsApp",
  telegram: "Telegram",
  discord: "Discord",
  slack: "Slack",
  linkedin: "LinkedIn",
  x: "X (Twitter)",
  bluesky: "Bluesky",
  facebook: "Facebook",
  google: "Google",
  bing: "Bing",
  outra: "Outra",
  votacoes: "Votações do Plenário",
  deputado: "Deputados",
  tema: "Temas de proposições",
};

function originName(origin: string, min: number) {
  if (origin === "") return "Direta ou desconhecida";
  if (origin === "*") return `Outras (menos de ${min} visitas cada)`;
  return origin;
}

interface OriginsBoardProps {
  origins: VisitOrigins;
}

/** Origin of visits and file downloads over the last 30 days, with definitions and limitations (Sobre page). */
export function OriginsBoard({ origins: o }: OriginsBoardProps) {
  // One row per origin, with visits to site pages and to embedded charts.
  const byOrigin = new Map<string, { pagina: number; incorporado: number }>();
  for (const v of o.visitas) {
    const line = byOrigin.get(v.origem) ?? { pagina: 0, incorporado: 0 };
    line[v.tipo] += v.visitas;
    byOrigin.set(v.origem, line);
  }
  const rows = [...byOrigin.entries()].sort((a, b) => b[1].pagina + b[1].incorporado - (a[1].pagina + a[1].incorporado));
  const period = `${data(o.inicio)} a ${data(o.fim)}`;

  return (
    <div className="space-y-5">
      <div className="grid gap-6 lg:grid-cols-2">
        <table className="w-full text-sm">
          <caption className="mb-2 text-left font-semibold">Origem das visitas, {period}</caption>
          <thead>
            <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
              <th scope="col" className="py-2 font-medium">
                Origem
              </th>
              <th scope="col" className="py-2 text-right font-medium">
                Visitas ao site
              </th>
              <th scope="col" className="py-2 text-right font-medium">
                Gráficos incorporados
              </th>
            </tr>
          </thead>
          <tbody>
            {rows.length === 0 && (
              <tr>
                <td colSpan={3} className="muted py-2">
                  Nenhuma visita no período.
                </td>
              </tr>
            )}
            {rows.map(([origin, n]) => (
              <tr key={origin} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                <th scope="row" className="py-2 text-left font-medium break-all">
                  {originName(origin, o.minimoPorOrigem)}
                </th>
                <td className="py-2 text-right tabular-nums">{number(n.pagina)}</td>
                <td className="py-2 text-right tabular-nums">{number(n.incorporado)}</td>
              </tr>
            ))}
          </tbody>
        </table>

        <table className="w-full text-sm">
          <caption className="mb-2 text-left font-semibold">Arquivos que não são páginas, {period}</caption>
          <thead>
            <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
              <th scope="col" className="py-2 font-medium">
                Arquivo
              </th>
              <th scope="col" className="py-2 font-medium">
                Plataforma, feed ou conjunto
              </th>
              <th scope="col" className="py-2 text-right font-medium">
                Requisições
              </th>
            </tr>
          </thead>
          <tbody>
            {o.arquivos.length === 0 && (
              <tr>
                <td colSpan={3} className="muted py-2">
                  Nenhuma requisição no período.
                </td>
              </tr>
            )}
            {o.arquivos.map((a) => (
              <tr key={`${a.tipo}-${a.detalhe}`} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                <th scope="row" className="py-2 text-left font-medium">
                  {FILE_LABELS[a.tipo] ?? a.tipo}
                </th>
                <td className="py-2">{DETAIL_LABELS[a.detalhe] ?? a.detalhe}</td>
                <td className="py-2 text-right tabular-nums">{number(a.requisicoes)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
        <div>
          <h3 className="font-semibold">Definições</h3>
          <dl className="muted mt-1 space-y-1">
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Origem: </dt>
              <dd className="inline">
                o site indicado pelo cabeçalho Referer na primeira página do dia de cada visita, sem “www.”. Cada visita tem uma origem só.
              </dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Gráficos incorporados: </dt>
              <dd className="inline">visitas cuja primeira página do dia foi um gráfico exibido dentro de outro site; a origem é esse site.</dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Requisição: </dt>
              <dd className="inline">
                cada pedido de um arquivo. Imagens de prévia e sitemaps são pedidos por robôs de plataformas e buscadores, não por pessoas.
              </dd>
            </div>
          </dl>
        </div>
        <div>
          <h3 className="font-semibold">Limitações</h3>
          <ul className="muted mt-1 list-disc space-y-1 pl-5">
            <li>
              O Referer falta com frequência: aplicativos de mensagem e de e-mail não o enviam, e navegadores e extensões podem suprimi-lo. “Direta ou
              desconhecida” inclui esses casos e não significa que o endereço foi digitado.
            </li>
            <li>O Referer é enviado pelo navegador e pode ser falsificado.</li>
            <li>
              Origens com menos de {o.minimoPorOrigem} visitas no período aparecem somadas em “outras”, para não expor endereços de pouca circulação,
              como a rede interna de uma empresa.
            </li>
            <li>
              Uma plataforma pode buscar a imagem de prévia uma vez e reutilizá-la para todos que veem o link: o número de prévias não é o número de
              pessoas que viram o link.
            </li>
          </ul>
        </div>
      </div>
    </div>
  );
}

const BINS: Record<string, string> = { "18-24": "18 a 24", "25-34": "25 a 34", "35-44": "35 a 44", "45-59": "45 a 59", "60+": "60 ou mais" };

/** Registered audience by state (UF), age group and usage profile, with each group's share of the total. */
const USES: Record<PublicUsage["acao"], string> = {
  ALERTAS: "seguem algum item",
  CHAVES: "têm chave de API ativa",
};

function publicTable(title: string, groups: PublicGroup[], total: number, name: (g: string) => string) {
  return (
    <table className="w-full text-sm">
      <caption className="mb-2 text-left font-semibold">{title}</caption>
      <tbody>
        {groups.map((g) => (
          <tr key={g.grupo} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
            <th scope="row" className="py-1.5 text-left font-medium">
              {g.grupo === "OUTROS" ? "Outros" : name(g.grupo)}
            </th>
            <td className="py-1.5 text-right tabular-nums">{number(g.contas)}</td>
            <td className="muted w-16 py-1.5 text-right tabular-nums">{fraction(g.contas / total)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

interface PublicTablesProps {
  groups: Pick<PublicStats, "porUf" | "porFaixa" | "porPerfil">;
  total: number;
}

function PublicTables({ groups, total }: PublicTablesProps) {
  return (
    <div className="grid gap-6 lg:grid-cols-3">
      {publicTable("Por UF de residência", groups.porUf, total, (g) => STATES.find((u) => u.acronym === g)?.name ?? g)}
      {publicTable("Por faixa etária", groups.porFaixa, total, (g) => BINS[g] ?? g)}
      {publicTable("Por perfil de uso", groups.porPerfil, total, profileTitle)}
    </div>
  );
}

interface PublicBoardProps {
  publicStats: PublicStats;
}

/** Aggregated public of the accounts (state, age range, usage profile), only for groups of at least 5 accounts. */
export function PublicBoard({ publicStats: p }: PublicBoardProps) {
  if (p.total == null) return <p className="muted text-sm">Ainda não há contas suficientes para publicar estes totais.</p>;
  const total = p.total;
  const uses = (p.uso ?? []).filter((u) => u.contas != null);

  return (
    <div className="space-y-4">
      <p className="text-sm">
        <span className="font-semibold tabular-nums">{number(total)}</span> contas com perfil completo.
      </p>
      <PublicTables groups={p} total={total} />
      {uses.length > 0 && (
        <div className="space-y-2 border-t border-slate-200 pt-4 dark:border-slate-700">
          <h3 className="font-semibold">Uso das funcionalidades da conta</h3>
          {uses.map((u) => (
            <details key={u.acao} className="text-sm">
              <summary className="cursor-pointer">
                <span className="font-semibold tabular-nums">{number(u.contas!)}</span> contas ({fraction(u.contas! / total)}) {USES[u.acao]}
              </summary>
              <div className="mt-3">
                <PublicTables groups={u} total={u.contas!} />
              </div>
            </details>
          ))}
        </div>
      )}
      <p className="muted text-xs">
        Perfil declarado no cadastro. Uso das funcionalidades na data da consulta, entre as contas com perfil completo; percentuais das tabelas de uso
        sobre as contas que usam a funcionalidade. Grupos com menos de 5 contas são somados em “Outros”, e uma funcionalidade usada por menos de 5
        contas não aparece.
      </p>
    </div>
  );
}
