/**
 * Visit counter. The units are defined where they appear: a "visita" (visit) is a distinct browser on a given day,
 * and over a longer period it is the sum of the days (not the number of distinct people, which the method does not
 * measure).
 *
 * @module ~/components/visits
 * @layer presentation
 */
import { HorizontalBars, type Bar } from "./charts";
import { data, fraction, number } from "~/lib/format";
import { profileTitle, STATES } from "~/lib/profile";
import type { PublicGroup, VisitOrigins, VisitsPeriod, PublicStats, PublicUsage, Visits } from "~/types/references";

const PERIODS: { key: keyof Omit<Visits, "desde" | "origens">; label: string }[] = [
  { key: "hoje", label: "Hoje" },
  { key: "semana", label: "Esta semana" },
  { key: "mes", label: "Este mês" },
  { key: "ano", label: "Este ano" },
  { key: "total", label: "Desde o início" },
];

interface VisitsBoardProps {
  visits: Visits;
}

/** Visits and page views per period, as figures, with the counting method folded away (Sobre page). */
export function VisitsBoard({ visits }: VisitsBoardProps) {
  return (
    <div className="space-y-4">
      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
        {PERIODS.map(({ key, label }) => {
          const p: VisitsPeriod = visits[key];
          return (
            <div
              key={key}
              className={`rounded-lg border border-slate-200 p-4 dark:border-slate-700 ${key === "total" ? "col-span-2 sm:col-span-1" : ""}`}
            >
              <dt className="muted text-xs">
                {label}
                {key === "total" && p.inicio && <span className="block">desde {data(p.inicio)}</span>}
              </dt>
              <dd className="mt-1 text-2xl font-semibold tracking-tight tabular-nums">{number(p.visitas)}</dd>
              <dd className="muted text-xs tabular-nums">
                {number(p.paginas)} {p.paginas === 1 ? "página vista" : "páginas vistas"}
              </dd>
            </div>
          );
        })}
      </dl>

      <details className="text-sm">
        <summary className="cursor-pointer font-medium">Como contamos</summary>
        <ul className="muted mt-2 list-disc space-y-1.5 pl-5 leading-relaxed">
          <li>
            <strong className="font-medium text-slate-800 dark:text-slate-200">Visita</strong> é um navegador diferente num mesmo dia, não importa
            quantas páginas ele abra. Em períodos maiores, os dias se somam: quem volta em outro dia conta de novo.
          </li>
          <li>
            <strong className="font-medium text-slate-800 dark:text-slate-200">Página vista</strong> é cada página aberta, inclusive ao navegar de uma
            para outra.
          </li>
          <li>Sem cookies e sem identificar ninguém: a contagem é feita no servidor, e um dia não é ligado ao outro.</li>
          <li>
            Robôs conhecidos, como buscadores e prévias de links, ficam de fora. Ainda assim é uma estimativa: robôs disfarçados podem somar, e várias
            pessoas na mesma rede podem contar como uma.
          </li>
          <li>Dias e semanas seguem o horário de Brasília; a semana começa na segunda-feira.</li>
        </ul>
      </details>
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
  if (origin === "") return "Direto ou desconhecido";
  if (origin === "*") return `Outros sites (menos de ${min} visitas cada)`;
  return origin;
}

interface OriginsBoardProps {
  origins: VisitOrigins;
}

/** Where the visits came from over the last 30 days, as a ranking, with files and method folded away (Sobre page). */
export function OriginsBoard({ origins: o }: OriginsBoardProps) {
  // One bar per origin: visits to site pages plus visits that started on an embedded chart.
  const byOrigin = new Map<string, { pagina: number; incorporado: number }>();
  for (const v of o.visitas) {
    const line = byOrigin.get(v.origem) ?? { pagina: 0, incorporado: 0 };
    line[v.tipo] += v.visitas;
    byOrigin.set(v.origem, line);
  }
  const bars: Bar[] = [...byOrigin.entries()]
    .map(([origin, n]) => ({
      key: origin || "direto",
      label: <span className="break-all">{originName(origin, o.minimoPorOrigem)}</span>,
      value: n.pagina + n.incorporado,
      text: number(n.pagina + n.incorporado),
      detail: n.incorporado ? `${number(n.incorporado)} por gráfico incorporado` : undefined,
    }))
    .sort((a, b) => b.value - a.value);
  const requests = o.arquivos.reduce((sum, a) => sum + a.requisicoes, 0);

  return (
    <div className="space-y-4">
      <p className="muted text-xs tabular-nums">
        De {data(o.inicio)} a {data(o.fim)}.
      </p>
      {bars.length ? <HorizontalBars bars={bars} wideLabel /> : <p className="muted text-sm">Nenhuma visita no período.</p>}

      {o.arquivos.length > 0 && (
        <details className="text-sm">
          <summary className="cursor-pointer font-medium">
            Prévias, sitemaps, feeds e downloads <span className="muted font-normal tabular-nums">({number(requests)} pedidos)</span>
          </summary>
          <p className="muted mt-2 text-xs">
            Pedidos feitos sobretudo por robôs de plataformas e buscadores, não por pessoas. Uma plataforma pode buscar a prévia uma vez e mostrá-la a
            muita gente.
          </p>
          <table className="mt-2 w-full max-w-xl text-sm">
            <caption className="sr-only">Pedidos de arquivos que não são páginas</caption>
            <tbody>
              {o.arquivos.map((a) => (
                <tr key={`${a.tipo}-${a.detalhe}`} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                  <th scope="row" className="py-1.5 text-left font-medium">
                    {FILE_LABELS[a.tipo] ?? a.tipo}
                  </th>
                  <td className="muted py-1.5">{DETAIL_LABELS[a.detalhe] ?? a.detalhe}</td>
                  <td className="py-1.5 text-right tabular-nums">{number(a.requisicoes)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      )}

      <details className="text-sm">
        <summary className="cursor-pointer font-medium">Como a origem é identificada</summary>
        <ul className="muted mt-2 list-disc space-y-1.5 pl-5 leading-relaxed">
          <li>A origem é o site informado pelo navegador (cabeçalho Referer) ao abrir a primeira página do dia. Cada visita tem uma origem só.</li>
          <li>
            “Direto ou desconhecido” inclui quem digitou o endereço e quem veio de aplicativos de mensagem e de e-mail, que não informam a origem.
          </li>
          <li>
            Sites com menos de {o.minimoPorOrigem} visitas no período são somados em “Outros sites”, para não expor endereços pouco conhecidos, como a
            rede interna de uma empresa.
          </li>
          <li>O navegador pode omitir ou falsificar essa informação; trate os números como indicação, não como medida exata.</li>
        </ul>
      </details>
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
