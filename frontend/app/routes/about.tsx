/**
 * About the project: goals, methodology with the definition of every metric, general caveats, data sources and
 * updates, visits and technology.
 *
 * @module ~/routes/about
 * @layer presentation
 * @route /sobre
 */
import { Link, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/about";
import type { loader as rootLoader } from "~/root";
import {
  IconAlert,
  IconDownload,
  IconDatabase,
  IconCode,
  IconExternal,
  IconGithub,
  IconInstitution,
  IconLinkedin,
  IconOk,
  IconNetwork,
  IconScreen,
} from "~/components/icons";
import { PageSummary, type SummaryGroup } from "~/components/summary";
import { SourceCard } from "~/components/source";
import { OriginsBoard, PublicBoard, VisitsBoard } from "~/components/visits";
import { Section, PageTitle } from "~/components/ui";
import { publicStats, dataStatus, sourceStatus, visits } from "~/server/references.server";
import { latestLoad } from "~/lib/citation";
import { config } from "~/lib/config.server";
import { data, instant, number } from "~/lib/format";
import { DEFINITIONS, GENERAL_CAVEATS } from "~/lib/metrics";
import { resourceName } from "~/lib/resources";
import { PageMeta } from "~/components/sharing";

export async function loader(_args: Route.LoaderArgs) {
  // The page stays useful without the data status or the source status.
  const [situation, source, count, registered] = await Promise.allSettled([
    dataStatus(),
    sourceStatus(),
    visits(),
    config.accounts ? publicStats() : Promise.reject(),
  ]);
  return {
    publicStats: registered.status === "fulfilled" ? registered.value : null,
    status: situation.status === "fulfilled" ? situation.value : null,
    source: source.status === "fulfilled" ? source.value : null,
    visits: count.status === "fulfilled" ? count.value : null,
  };
}

/** Who develops the project. `linkedin` null: the button does not appear. */
const AUTHOR = {
  name: "Gustavo Machado",
  local: "Porto Alegre, RS",
  photo: "/autor/gustavo-machado.webp",
  github: "https://github.com/GustavoMachado-dev",
  linkedin: "https://www.linkedin.com/in/gustavomachado-dev/" as string | null,
};

const FLOW = [
  { icon: IconInstitution, title: "Câmara dos Deputados", text: "Arquivos anuais (CSV e JSON) e a API de Dados Abertos." },
  { icon: IconDownload, title: "Ingestão", text: "Baixa cada arquivo, pula os que não mudaram (pelo hash) e grava no banco com COPY e scripts SQL." },
  { icon: IconDatabase, title: "PostgreSQL", text: "Dados normalizados e tabelas de resumo, prontas para consulta." },
  { icon: IconNetwork, title: "Análise em memória", text: "Os votos de cada legislatura numa matriz: proximidade, fidelidade e coesão." },
  { icon: IconCode, title: "API REST", text: "Java 21 e Spring Boot 4: validação, limite de requisições, cache e OpenAPI." },
  { icon: IconScreen, title: "Este site", text: "React Router 8 com renderização no servidor e Tailwind CSS 4." },
];

const STACK = [
  ["Java 21", "linguagem do backend"],
  ["Spring Boot 4", "API, segurança, cache e agendamento"],
  ["PostgreSQL 18", "banco, com busca textual em português"],
  ["Flyway", "migrações versionadas do esquema"],
  ["OpenAPI", "documentação navegável da API"],
  ["React 19", "interface"],
  ["React Router 8", "rotas, carregamento de dados e SSR"],
  ["Tailwind CSS 4", "estilo, modo claro e escuro"],
  ["PWA", "app instalável no celular: manifesto e service worker"],
];

const DECISIONS = [
  {
    title: "Banco como fonte, não cache",
    text: "A Câmara só alimenta o banco. Uma pesquisa de visitante nunca chama a Câmara: as respostas não dependem da disponibilidade dela.",
  },
  {
    title: "Arquivos em massa para o histórico",
    text: "Anos inteiros chegam por arquivos anuais com COPY, em vez de milhares de chamadas à API. O ano corrente é recarregado todo dia, e o hash evita reprocessar o que não mudou.",
  },
  {
    title: "Matriz de votos em memória",
    text: "Os votos de uma legislatura cabem em menos de 1 MB. Proximidade, fidelidade e o mapa de voto são calculados sobre essa matriz, sem consultas pesadas ao banco.",
  },
  {
    title: "Resumos prontos para leitura",
    text: "Gastos por mês, votos por partido e métricas por deputado ficam em tabelas de resumo, recalculadas a cada carga. As páginas consultam dados já agregados.",
  },
  {
    title: "Regras fora do framework",
    text: "Regras como fidelidade, coesão e “acima do padrão” são funções puras no núcleo, sem Spring nem banco, testadas isoladamente.",
  },
  {
    title: "Testes com banco real, sem Docker",
    text: "Os testes de integração sobem um PostgreSQL embutido e servem arquivos da Câmara localmente: API e ingestão testadas de ponta a ponta, offline.",
  },
  {
    title: "Carga sob demanda",
    text: "Uma proposição que ainda não está na base é pedida à Câmara por uma fila; a página informa a espera e consulta de novo (HTTP 202 + Retry-After).",
  },
  {
    title: "Aplicativo instalável, sem lojas",
    text: "O mesmo site se instala no celular como app (PWA): ícone na tela de início, tela cheia e atalhos, sem App Store nem Google Play. Não há revisão de loja nem versão a manter para cada sistema, e a atualização chega no próximo acesso. O service worker guarda só a parte estática e mostra um aviso sem conexão; os dados vêm sempre do servidor, porque mudam a cada carga.",
  },
  {
    title: "Estado na URL e no servidor",
    text: "Filtros, ordenação e página ficam na URL (links compartilháveis). O frontend busca os dados no servidor e entrega HTML pronto, que funciona até sem JavaScript.",
  },
];

/** Datasets the update table shows (the others are parts of them). */
const DISPLAYED_RESOURCES = new Set([
  "deputados",
  "despesas",
  "votacoes",
  "votacoes_votos",
  "proposicoes",
  "proposicoes_tramitacoes",
  "eventos",
  "frentes",
  "orgaos",
  "partidos",
]);

export default function About({ loaderData }: Route.ComponentProps) {
  const { status: situation, source, visits: count } = loaderData;
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const publicApi = root?.publicApi;

  const latest = new Map<string, { years: number[]; completedAt: string | null }>();
  for (const c of situation?.cargas ?? []) {
    if (!DISPLAYED_RESOURCES.has(c.recurso)) continue;
    const current = latest.get(c.recurso) ?? { years: [], completedAt: null };
    if (c.ano != null) current.years.push(c.ano);
    if (c.concluidaEm && (!current.completedAt || c.concluidaEm > current.completedAt)) current.completedAt = c.concluidaEm;
    latest.set(c.recurso, current);
  }
  const lastLoad = latestLoad((situation?.cargas ?? []).filter((c) => DISPLAYED_RESOURCES.has(c.recurso)));

  const totals = situation?.totais;
  const baseYears = [...latest.values()].flatMap((u) => u.years);

  const groups: SummaryGroup[] = [
    {
      title: "Projeto",
      items: [
        { id: "projeto", title: "Objetivo e critérios" },
        { id: "autoria", title: "Autoria" },
      ],
    },
    {
      title: "Métricas",
      items: [
        { id: "metodologia", title: "Metodologia" },
        { id: "ressalvas", title: "Ressalvas gerais" },
      ],
    },
    {
      title: "Dados",
      items: [
        { id: "atualizacao", title: "Fontes e atualização" },
        { id: "creditos", title: "Créditos da fonte" },
        { id: "fonte", title: "Situação da fonte" },
      ],
    },
    {
      title: "Uso do site",
      items: [
        { id: "visitas", title: "Visitas" },
        ...(loaderData.publicStats ? [{ id: "publico", title: "Público cadastrado" }] : []),
        ...(count?.origens ? [{ id: "origens", title: "Origem das visitas" }] : []),
      ],
    },
    {
      title: "Tecnologia",
      items: [
        { id: "arquitetura", title: "Arquitetura" },
        { id: "tecnologias", title: "Tecnologias" },
        { id: "decisoes", title: "Decisões técnicas" },
      ],
    },
  ];

  return (
    <>
      <PageMeta title="Sobre o projeto" />
      <PageTitle
        overline="Projeto independente"
        title="Sobre o projeto"
        description="De onde vêm os dados, como cada número é calculado, o que ele não mostra e como o site funciona."
      />

      <div className="grid-12">
        <div className="col-span-12 space-y-9 xl:col-span-9">
          <PageSummary groups={groups} shape="row" />

          {/* ---------------------------------------------------------------- project */}
          <section id="projeto" className="card scroll-mt-20 overflow-hidden">
            <div className="grid gap-6 p-6 lg:grid-cols-2 lg:p-9">
              <div>
                <h2 className="label">Objetivo</h2>
                <p className="mt-2 text-lg leading-relaxed text-pretty">
                  Reunir num só lugar os dados públicos da Câmara dos Deputados (gastos da cota parlamentar, votos, proposições, tramitações e
                  presenças) e torná-los fáceis de consultar e comparar.
                </p>
                <p className="muted mt-3 text-sm leading-relaxed">
                  Na Câmara, esses dados ficam espalhados em dezenas de arquivos e serviços, com identificadores diferentes entre si, o que dificulta
                  cruzá-los.
                </p>
              </div>
              <div>
                <h2 className="label">Critérios</h2>
                <ul className="mt-2 space-y-2 text-sm leading-relaxed">
                  {[
                    "Toda métrica segue uma regra publicada nesta página.",
                    "Cada número vem com uma referência (a mediana da Câmara), a fonte e as ressalvas.",
                    "Os textos descrevem o que foi registrado, sem julgar deputados ou partidos.",
                    "Nenhuma cor representa partido.",
                    "Projeto independente, sem vínculo com a Câmara dos Deputados.",
                  ].map((c) => (
                    <li key={c} className="flex gap-2">
                      <IconOk className="mt-0.5 size-4 shrink-0 text-brand-600 dark:text-brand-400" />
                      {c}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
            {totals && (
              <dl className="grid grid-cols-2 border-t border-slate-200 bg-slate-50/70 sm:grid-cols-3 lg:grid-cols-6 dark:border-slate-700 dark:bg-slate-900/40">
                {(
                  [
                    ["Deputados", totals.deputados],
                    ["Proposições", totals.proposicoes],
                    ["Votações", totals.votacoes],
                    ["Votos", totals.votos],
                    ["Despesas", totals.despesas],
                    ["Eventos", totals.eventos],
                  ] as const
                ).map(([label, value]) => (
                  <div key={label} className="px-6 py-4">
                    <dt className="muted text-xs">{label}</dt>
                    <dd className="text-xl font-semibold tracking-tight tabular-nums">{number(value)}</dd>
                  </div>
                ))}
              </dl>
            )}
          </section>

          <section id="autoria" className="card flex scroll-mt-20 flex-col gap-6 p-6 sm:flex-row sm:items-center lg:px-9">
            <img
              src={AUTHOR.photo}
              alt=""
              width={96}
              height={96}
              className="size-20 shrink-0 rounded-full object-cover ring-4 ring-brand-100 dark:ring-brand-900/60"
            />
            <div className="min-w-0 flex-1">
              <h2 className="label">Autoria</h2>
              <p className="mt-1 text-xl font-semibold tracking-tight">{AUTHOR.name}</p>
              <p className="muted mt-0.5 text-sm">Desenvolvimento e manutenção do NexoPúblico · {AUTHOR.local}</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <a href={AUTHOR.github} target="_blank" rel="noreferrer me" className="btn">
                <IconGithub /> GitHub
              </a>
              {AUTHOR.linkedin && (
                <a href={AUTHOR.linkedin} target="_blank" rel="noreferrer me" className="btn">
                  <IconLinkedin /> LinkedIn
                </a>
              )}
            </div>
          </section>

          {/* ---------------------------------------------------------------- metrics */}
          <Chapter number={1} title="Métricas" />
          <section id="metodologia" className="scroll-mt-20">
            <h3 className="mb-1 text-base font-semibold">Metodologia</h3>
            <p className="muted mb-4 text-sm">Como cada número do site é calculado e o que ele não mostra.</p>
            <ul className="grid gap-3 md:grid-cols-2">
              {Object.entries(DEFINITIONS).map(([key, d]) => (
                <li key={key} className="card flex flex-col p-4">
                  <h4 className="font-semibold">{d.title}</h4>
                  <p className="mt-1.5 text-sm leading-relaxed text-pretty">{d.definition}</p>
                  {"caveats" in d && d.caveats && (d.caveats as string[]).length > 0 && (
                    <p className="muted mt-3 border-t border-slate-200 pt-3 text-xs leading-relaxed dark:border-slate-700">
                      {(d.caveats as string[]).join(" ")}
                    </p>
                  )}
                </li>
              ))}
            </ul>
          </section>

          <section
            id="ressalvas"
            className="scroll-mt-20 rounded-xl border-l-4 border-amber-400 bg-amber-50 p-6 text-sm text-amber-950 dark:border-amber-500 dark:bg-amber-950/40 dark:text-amber-100"
          >
            <h3 className="flex items-center gap-2 font-semibold">
              <IconAlert className="size-4" /> Ressalvas gerais
            </h3>
            <ul className="mt-2 list-disc space-y-1 pl-5 marker:text-amber-500">
              {GENERAL_CAVEATS.map((r) => (
                <li key={r}>{r}</li>
              ))}
              <li>Um gasto “acima do padrão” indica um valor incomum para a categoria, não uma irregularidade.</li>
            </ul>
          </section>

          {/* ---------------------------------------------------------------- data */}
          <Chapter number={2} title="Dados" />
          <Section
            id="atualizacao"
            className="scroll-mt-20"
            title="Fontes e atualização"
            description={
              <>
                Todos os dados vêm do portal de{" "}
                <a href="https://dadosabertos.camara.leg.br/" target="_blank" rel="noreferrer" className="link">
                  Dados Abertos da Câmara dos Deputados
                </a>
                {baseYears.length > 0 && (
                  <>
                    {" "}
                    e cobrem de {Math.min(...baseYears)} a {Math.max(...baseYears)}
                  </>
                )}
                .
              </>
            }
          >
            {situation ? (
              <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Conjuntos de dados na base">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="muted border-b border-slate-200 text-left dark:border-slate-700">
                      <th className="py-2 pr-3 font-medium">Conjunto</th>
                      <th className="py-2 pr-3 font-medium">Anos na base</th>
                      <th className="py-2 text-right font-medium">Última atualização</th>
                    </tr>
                  </thead>
                  <tbody>
                    {[...latest.entries()].map(([resource, u]) => (
                      <tr key={resource} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                        <td className="py-2 pr-3 font-medium">{resourceName(resource)}</td>
                        <td className="py-2 pr-3 tabular-nums">
                          {u.years.length ? (
                            <span className="chip tabular-nums">{`${Math.min(...u.years)}–${Math.max(...u.years)}`}</span>
                          ) : (
                            <span className="muted">cadastro</span>
                          )}
                        </td>
                        <td className="py-2 text-right tabular-nums">{instant(u.completedAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="muted text-sm">A situação das cargas está indisponível agora.</p>
            )}
            <p className="muted mt-4 text-xs">
              Não cobre o Senado, os dados eleitorais (TSE) nem as emendas ao orçamento. Quando a Câmara corrige um dado, a correção aparece aqui na
              atualização seguinte.
            </p>
          </Section>

          <Section title="Créditos da fonte" id="creditos" className="scroll-mt-20">
            <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,2fr)]">
              <a
                href="https://dadosabertos.camara.leg.br/"
                target="_blank"
                rel="noreferrer"
                className="flex flex-col items-start justify-center gap-4 rounded-lg bg-slate-900 p-6 ring-1 ring-slate-900/10 dark:bg-slate-950 dark:ring-slate-700"
              >
                <img src="/fontes/camara-dados-abertos.png" alt="Dados Abertos" width={240} height={81} className="h-auto w-40" />
                <img src="/fontes/camara-deputados.png" alt="Câmara dos Deputados" width={226} height={24} className="h-auto w-56" />
                <span className="inline-flex items-center gap-1 text-sm font-medium text-white">
                  dadosabertos.camara.leg.br <IconExternal className="size-3" />
                </span>
              </a>
              <div className="space-y-3 text-sm leading-relaxed">
                <p>
                  Os registros são os publicados pela Câmara no portal de Dados Abertos: os arquivos anuais, para o histórico, e a API (versão 2),
                  para completar o que ainda não chegou neles. Totais, medianas, percentis e índices são calculados por este projeto, com as regras da{" "}
                  <a href="#metodologia" className="link">
                    Metodologia
                  </a>
                  .
                </p>
                <p>
                  O NexoPúblico é independente: a Câmara não revisa nem endossa este site. Os logotipos acima identificam a fonte e pertencem à Câmara
                  dos Deputados.
                </p>
                <div className="rounded-lg border border-slate-200 bg-slate-50/70 p-3 dark:border-slate-700 dark:bg-slate-900/40">
                  <h3 className="label mb-1">Como citar a fonte</h3>
                  <p className="font-serif">
                    CÂMARA DOS DEPUTADOS. <i>Dados Abertos da Câmara dos Deputados</i>. Brasília, DF. Disponível em:
                    https://dadosabertos.camara.leg.br/. Dados obtidos em {lastLoad ? data(lastLoad) : "—"}.
                  </p>
                </div>
                <div className="flex flex-wrap gap-2 pt-1">
                  <a href="https://dadosabertos.camara.leg.br/swagger/api.html" target="_blank" rel="noreferrer" className="btn">
                    Documentação da API da Câmara <IconExternal className="size-3" />
                  </a>
                  <a href="https://dadosabertos.camara.leg.br/swagger/arquivos.html" target="_blank" rel="noreferrer" className="btn">
                    Arquivos em massa <IconExternal className="size-3" />
                  </a>
                </div>
              </div>
            </div>
          </Section>

          <Section
            id="fonte"
            className="scroll-mt-20"
            title="Situação da fonte"
            description="Se a Câmara está respondendo e quando os dados foram atualizados pela última vez."
          >
            {source ? <SourceCard source={source} /> : <p className="muted text-sm">A situação da fonte está indisponível agora.</p>}
          </Section>

          {/* ---------------------------------------------------------------- site usage */}
          <Chapter number={3} title="Uso do site" />
          <Section
            id="visitas"
            className="scroll-mt-20"
            title="Visitas"
            description={
              <>
                Quantas vezes o site foi visitado, sem cookies e sem identificar ninguém. Mais na{" "}
                <Link to="/privacidade" className="link">
                  Política de privacidade
                </Link>
                .
              </>
            }
          >
            {count ? <VisitsBoard visits={count} /> : <p className="muted text-sm">A contagem de visitas está indisponível agora.</p>}
          </Section>

          {loaderData.publicStats && (
            <Section id="publico" className="scroll-mt-20" title="Público cadastrado">
              <PublicBoard publicStats={loaderData.publicStats} />
            </Section>
          )}

          {count?.origens && (
            <Section id="origens" className="scroll-mt-20" title="Origem das visitas" description="De onde vieram as visitas nos últimos 30 dias.">
              <OriginsBoard origins={count.origens} />
            </Section>
          )}

          {/* ---------------------------------------------------------------- technology */}
          <Chapter number={4} title="Tecnologia" />
          <Section id="arquitetura" className="scroll-mt-20" title="Arquitetura" description="O caminho de um dado, da Câmara até esta página.">
            <ol className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {FLOW.map((f, i) => (
                <li key={f.title} className="relative rounded-lg border border-slate-200 bg-white/60 p-4 dark:border-slate-700 dark:bg-slate-900/40">
                  <div className="flex items-center justify-between">
                    <span className="grid size-10 place-items-center rounded-lg bg-brand-100 text-brand-700 dark:bg-brand-900/60 dark:text-brand-300">
                      <f.icon className="size-5" />
                    </span>
                    <span className="muted font-mono text-xs tabular-nums">{String(i + 1).padStart(2, "0")}</span>
                  </div>
                  <div className="mt-3 text-sm font-semibold">{f.title}</div>
                  <p className="muted mt-1 text-xs leading-snug">{f.text}</p>
                </li>
              ))}
            </ol>
          </Section>

          <Section id="tecnologias" className="scroll-mt-20" title="Tecnologias">
            <div className="grid gap-6 md:grid-cols-2">
              {(
                [
                  ["Backend", STACK.slice(0, 5)],
                  ["Frontend", STACK.slice(5)],
                ] as const
              ).map(([group, items]) => (
                <div key={group}>
                  <h3 className="label mb-2">{group}</h3>
                  <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                    {items.map(([name, role]) => (
                      <li key={name} className="flex items-baseline justify-between gap-3 px-3 py-2">
                        <span className="text-sm font-semibold">{name}</span>
                        <span className="muted text-right text-xs">{role}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
            <div className="mt-6 flex flex-wrap gap-2">
              {publicApi && (
                <>
                  <a href={`${publicApi}/swagger-ui.html`} target="_blank" rel="noreferrer" className="btn">
                    Documentação da API (Swagger) <IconExternal className="size-3" />
                  </a>
                  <a href={`${publicApi}/v3/api-docs`} target="_blank" rel="noreferrer" className="btn">
                    Especificação OpenAPI <IconExternal className="size-3" />
                  </a>
                </>
              )}
              {root?.repository && (
                <a href={root.repository} target="_blank" rel="noreferrer" className="btn">
                  <IconGithub /> Código-fonte
                </a>
              )}
            </div>
          </Section>

          <Section id="decisoes" className="scroll-mt-20" title="Decisões técnicas">
            <ol className="grid gap-3 sm:grid-cols-2 2xl:grid-cols-4">
              {DECISIONS.map((d, i) => (
                <li key={d.title} className="rounded-lg border border-slate-200 p-4 dark:border-slate-700">
                  <div className="muted font-mono text-xs tabular-nums">{String(i + 1).padStart(2, "0")}</div>
                  <h3 className="mt-1 text-sm font-semibold">{d.title}</h3>
                  <p className="muted mt-1 text-sm leading-snug">{d.text}</p>
                </li>
              ))}
            </ol>
          </Section>
        </div>

        <aside className="hidden xl:col-span-3 xl:block">
          <PageSummary groups={groups} shape="column" />
        </aside>
      </div>
    </>
  );
}

interface ChapterProps {
  number: number;
  title: string;
}

/** Opening of a page chapter: number and title, with a rule running to the margin. */
function Chapter({ number: n, title }: ChapterProps) {
  return (
    <div className="flex items-center gap-3 pt-3" aria-hidden="true">
      <span className="font-mono text-xs text-brand-700 tabular-nums dark:text-brand-400">{String(n).padStart(2, "0")}</span>
      <span className="text-xs font-semibold tracking-widest text-slate-900 uppercase dark:text-slate-100">{title}</span>
      <span className="h-px flex-1 bg-slate-300 dark:bg-slate-700" />
    </div>
  );
}

export { ErrorBoundary } from "~/lib/route";
