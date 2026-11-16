import { Link, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/sobre";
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
} from "~/components/icones";
import { PageSummary, type SummaryGroup } from "~/components/sumario";
import { SourceCard } from "~/components/fonte";
import { OriginsBoard, PublicBoard, VisitsBoard } from "~/components/visitas";
import { Section, PageTitle } from "~/components/ui";
import { publicStats, dataStatus, sourceStatus, visits } from "~/server/referencias.server";
import { config } from "~/lib/config.server";
import { data, instant, number } from "~/lib/formato";
import { DEFINITIONS, GENERAL_CAVEATS } from "~/lib/metricas";
import { resourceName } from "~/lib/recursos";
import { PageMeta } from "~/components/compartilhamento";

export async function loader(_args: Route.LoaderArgs) {
  // The page stays useful without the data status or the source status.
  const [situation, source, count, registered] = await Promise.allSettled([
    dataStatus(),
    sourceStatus(),
    visits(),
    config.contas ? publicStats() : Promise.reject(),
  ]);
  return {
    publico: registered.status === "fulfilled" ? registered.value : null,
    situacao: situation.status === "fulfilled" ? situation.value : null,
    fonte: source.status === "fulfilled" ? source.value : null,
    visitas: count.status === "fulfilled" ? count.value : null,
  };
}

/** Who develops the project. `linkedin` null: the button does not appear. */
const AUTHOR = {
  nome: "Gustavo Machado",
  local: "Porto Alegre, RS",
  foto: "/autor/gustavo-machado.webp",
  github: "https://github.com/GustavoMachado-dev",
  linkedin: "https://www.linkedin.com/in/gustavomachado-dev/" as string | null,
};

const FLOW = [
  { icone: IconInstitution, titulo: "Câmara dos Deputados", texto: "Arquivos anuais em massa (CSV/JSON) e a API REST de Dados Abertos." },
  { icone: IconDownload, titulo: "Ingestão", texto: "Download, hash do arquivo (pula se não mudou), COPY para tabelas de carga e scripts SQL." },
  { icone: IconDatabase, titulo: "PostgreSQL", texto: "Núcleo normalizado (core) e tabelas de resumo (leitura) prontas para consulta." },
  { icone: IconNetwork, titulo: "Análise em memória", texto: "Matriz de votos por legislatura: proximidade, fidelidade e coesão." },
  { icone: IconCode, titulo: "API REST", texto: "Java 21 e Spring Boot 4: validação, limite de requisições, cache e OpenAPI." },
  { icone: IconScreen, titulo: "Este site", texto: "React Router 8 com renderização no servidor e Tailwind CSS 4." },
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
];

const DECISIONS = [
  {
    titulo: "Banco como fonte, não cache",
    texto: "A Câmara só alimenta o banco. Uma pesquisa de visitante nunca chama a Câmara: as respostas não dependem da disponibilidade dela.",
  },
  {
    titulo: "Arquivos em massa para o histórico",
    texto: "Anos inteiros chegam por arquivos anuais com COPY, em vez de milhares de chamadas à API. O ano corrente é recarregado todo dia, e o hash evita reprocessar o que não mudou.",
  },
  {
    titulo: "Matriz de votos em memória",
    texto: "Os votos de uma legislatura cabem em menos de 1 MB. Proximidade, fidelidade e o mapa de voto são calculados sobre essa matriz, sem consultas pesadas ao banco.",
  },
  {
    titulo: "Resumos prontos para leitura",
    texto: "Gastos por mês, votos por partido e métricas por deputado ficam em tabelas de resumo, recalculadas a cada carga. As páginas consultam dados já agregados.",
  },
  {
    titulo: "Regras fora do framework",
    texto: "Regras como fidelidade, coesão e “acima do padrão” são funções puras no núcleo, sem Spring nem banco, testadas isoladamente.",
  },
  {
    titulo: "Testes com banco real, sem Docker",
    texto: "Os testes de integração sobem um PostgreSQL embutido e servem arquivos da Câmara localmente: API e ingestão testadas de ponta a ponta, offline.",
  },
  {
    titulo: "Carga sob demanda",
    texto: "Uma proposição que ainda não está na base é pedida à Câmara por uma fila; a página informa a espera e consulta de novo (HTTP 202 + Retry-After).",
  },
  {
    titulo: "Estado na URL e no servidor",
    texto: "Filtros, ordenação e página ficam na URL (links compartilháveis). O frontend busca os dados no servidor e entrega HTML pronto, que funciona até sem JavaScript.",
  },
];

/** Datasets the update table shows (the others are parts of them). */
const DISPLAYED_RESOURCES = new Set([
  "deputados", "despesas", "votacoes", "votacoes_votos", "proposicoes", "proposicoes_tramitacoes", "eventos", "frentes",
  "orgaos", "partidos",
]);

export default function About({ loaderData }: Route.ComponentProps) {
  const { situacao: situation, fonte: source, visitas: count } = loaderData;
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const publicApi = root?.apiPublica;

  const latest = new Map<string, { anos: number[]; concluidaEm: string | null }>();
  for (const c of situation?.cargas ?? []) {
    if (!DISPLAYED_RESOURCES.has(c.recurso)) continue;
    const current = latest.get(c.recurso) ?? { anos: [], concluidaEm: null };
    if (c.ano != null) current.anos.push(c.ano);
    if (c.concluidaEm && (!current.concluidaEm || c.concluidaEm > current.concluidaEm)) current.concluidaEm = c.concluidaEm;
    latest.set(c.recurso, current);
  }
  const lastLoad = [...latest.values()].reduce<string | null>((m, u) => (u.concluidaEm && (!m || u.concluidaEm > m) ? u.concluidaEm : m), null);

  const totals = situation?.totais;
  const baseYears = [...latest.values()].flatMap((u) => u.anos);

  const groups: SummaryGroup[] = [
    { titulo: "Projeto", itens: [{ id: "projeto", titulo: "Objetivo e critérios" }, { id: "autoria", titulo: "Autoria" }] },
    { titulo: "Métricas", itens: [{ id: "metodologia", titulo: "Metodologia" }, { id: "ressalvas", titulo: "Ressalvas gerais" }] },
    {
      titulo: "Dados",
      itens: [
        { id: "atualizacao", titulo: "Fontes e atualização" },
        { id: "creditos", titulo: "Créditos da fonte" },
        { id: "fonte", titulo: "Situação da fonte" },
      ],
    },
    {
      titulo: "Uso do site",
      itens: [
        { id: "visitas", titulo: "Visitas" },
        ...(loaderData.publico ? [{ id: "publico", titulo: "Público cadastrado" }] : []),
        ...(count?.origens ? [{ id: "origens", titulo: "Origem das visitas" }] : []),
      ],
    },
    {
      titulo: "Tecnologia",
      itens: [
        { id: "arquitetura", titulo: "Arquitetura" },
        { id: "tecnologias", titulo: "Tecnologias" },
        { id: "decisoes", titulo: "Decisões técnicas" },
      ],
    },
  ];

  return (
    <>
      <PageMeta titulo="Sobre o projeto" />
      <PageTitle
        overline="Projeto independente"
        titulo="Sobre o projeto"
        descricao="Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico."
      />

      <div className="grade-12">
        <div className="col-span-12 space-y-9 xl:col-span-9">
          <PageSummary groups={groups} shape="linha" />

          {/* ---------------------------------------------------------------- project */}
          <section id="projeto" className="cartao scroll-mt-20 overflow-hidden">
            <div className="grid gap-6 p-6 lg:grid-cols-2 lg:p-9">
              <div>
                <h2 className="rotulo">Objetivo</h2>
                <p className="mt-2 text-lg leading-relaxed text-pretty">
                  Reunir numa base consultável os dados que a Câmara dos Deputados já publica: despesas da cota parlamentar, votos,
                  proposições, tramitações e presenças.
                </p>
                <p className="suave mt-3 text-sm leading-relaxed">
                  Na origem, esses dados ficam distribuídos em dezenas de endpoints e arquivos anuais, com identificadores diferentes
                  entre si, o que dificulta cruzá-los.
                </p>
              </div>
              <div>
                <h2 className="rotulo">Critérios</h2>
                <ul className="mt-2 space-y-2 text-sm leading-relaxed">
                  {[
                    "Cada métrica segue uma regra descrita nesta página.",
                    "Os valores são apresentados com a mediana da Câmara como referência, a fonte e as ressalvas.",
                    "Os textos descrevem o que foi registrado, sem avaliar deputados ou partidos.",
                    "Nenhuma cor representa partido.",
                    "O projeto não tem vínculo com a Câmara dos Deputados.",
                  ].map((c) => (
                    <li key={c} className="flex gap-2">
                      <IconOk className="mt-0.5 size-4 shrink-0 text-marca-600 dark:text-marca-400" />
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
                    <dt className="suave text-xs">{label}</dt>
                    <dd className="text-xl font-semibold tracking-tight tabular-nums">{number(value)}</dd>
                  </div>
                ))}
              </dl>
            )}
          </section>

          <section id="autoria" className="cartao flex scroll-mt-20 flex-col gap-6 p-6 sm:flex-row sm:items-center lg:px-9">
            <img src={AUTHOR.foto} alt="" width={96} height={96} className="size-20 shrink-0 rounded-full object-cover ring-4 ring-marca-100 dark:ring-marca-900/60" />
            <div className="min-w-0 flex-1">
              <h2 className="rotulo">Autoria</h2>
              <p className="mt-1 text-xl font-semibold tracking-tight">{AUTHOR.nome}</p>
              <p className="suave mt-0.5 text-sm">
                Desenvolvimento e manutenção do NexoPúblico · {AUTHOR.local}
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <a href={AUTHOR.github} target="_blank" rel="noreferrer me" className="botao">
                <IconGithub /> GitHub
              </a>
              {AUTHOR.linkedin && (
                <a href={AUTHOR.linkedin} target="_blank" rel="noreferrer me" className="botao">
                  <IconLinkedin /> LinkedIn
                </a>
              )}
            </div>
          </section>

          {/* ---------------------------------------------------------------- metrics */}
          <Chapter number={1} titulo="Métricas" />
          <section id="metodologia" className="scroll-mt-20">
            <h3 className="mb-1 text-base font-semibold">Metodologia</h3>
            <p className="suave mb-4 text-sm">Como cada métrica é calculada.</p>
            <ul className="grid gap-3 md:grid-cols-2">
              {Object.entries(DEFINITIONS).map(([key, d]) => (
                <li key={key} className="cartao flex flex-col p-4">
                  <h4 className="font-semibold">{d.titulo}</h4>
                  <p className="mt-1.5 text-sm leading-relaxed text-pretty">{d.definicao}</p>
                  {"ressalvas" in d && d.ressalvas && (d.ressalvas as string[]).length > 0 && (
                    <p className="suave mt-3 border-t border-slate-200 pt-3 text-xs leading-relaxed dark:border-slate-700">
                      {(d.ressalvas as string[]).join(" ")}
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
          <Chapter number={2} titulo="Dados" />
          <Section
            id="atualizacao"
            className="scroll-mt-20"
            titulo="Fontes e atualização"
            descricao={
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
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="suave border-b border-slate-200 text-left dark:border-slate-700">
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
                          {u.anos.length ? (
                            <span className="chip tabular-nums">{`${Math.min(...u.anos)}–${Math.max(...u.anos)}`}</span>
                          ) : (
                            <span className="suave">cadastro</span>
                          )}
                        </td>
                        <td className="py-2 text-right tabular-nums">{instant(u.concluidaEm)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="suave text-sm">A situação das cargas está indisponível agora.</p>
            )}
            <p className="suave mt-4 text-xs">
              Fora do escopo: Senado, dados eleitorais (TSE) e emendas orçamentárias. Um dado corrigido pela Câmara aparece aqui na
              próxima carga.
            </p>
          </Section>

          <Section titulo="Créditos da fonte" id="creditos" className="scroll-mt-20">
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
                  Os dados deste site vêm do portal de Dados Abertos da Câmara dos Deputados: a API REST (versão 2), para cadastros e
                  atualizações recentes, e os arquivos anuais em massa, para o histórico. Os registros são os publicados pela Câmara;
                  totais, medianas, percentis e índices são calculados por este projeto, com as regras descritas em{" "}
                  <a href="#metodologia" className="link">
                    Metodologia
                  </a>
                  .
                </p>
                <p>
                  O NexoPúblico é um projeto independente, sem vínculo com a Câmara dos Deputados, que não revisa nem endossa este
                  site. Os logotipos acima identificam a fonte e pertencem à Câmara dos Deputados.
                </p>
                <div className="rounded-lg border border-slate-200 bg-slate-50/70 p-3 dark:border-slate-700 dark:bg-slate-900/40">
                  <h3 className="rotulo mb-1">Como citar a fonte</h3>
                  <p className="font-serif">
                    CÂMARA DOS DEPUTADOS. <i>Dados Abertos da Câmara dos Deputados</i>. Brasília, DF. Disponível em:
                    https://dadosabertos.camara.leg.br/. Dados obtidos em {lastLoad ? data(lastLoad) : "—"}.
                  </p>
                </div>
                <div className="flex flex-wrap gap-2 pt-1">
                  <a href="https://dadosabertos.camara.leg.br/swagger/api.html" target="_blank" rel="noreferrer" className="botao">
                    Documentação da API da Câmara <IconExternal className="size-3" />
                  </a>
                  <a href="https://dadosabertos.camara.leg.br/swagger/arquivos.html" target="_blank" rel="noreferrer" className="botao">
                    Arquivos em massa <IconExternal className="size-3" />
                  </a>
                </div>
              </div>
            </div>
          </Section>

          <Section id="fonte" className="scroll-mt-20" titulo="Situação da fonte" descricao="Disponibilidade da fonte e situação das atualizações.">
            {source ? <SourceCard source={source} /> : <p className="suave text-sm">A situação da fonte está indisponível agora.</p>}
          </Section>

          {/* ---------------------------------------------------------------- site usage */}
          <Chapter number={3} titulo="Uso do site" />
          <Section
            id="visitas"
            className="scroll-mt-20"
            titulo="Visitas"
            descricao={
              <>
                Contagem agregada, sem cookies. Ver também a{" "}
                <Link to="/privacidade" className="link">
                  Política de privacidade
                </Link>
                .
              </>
            }
          >
            {count ? <VisitsBoard visits={count} /> : <p className="suave text-sm">A contagem de visitas está indisponível agora.</p>}
          </Section>

          {loaderData.publico && (
            <Section id="publico" className="scroll-mt-20" titulo="Público cadastrado">
              <PublicBoard publicStats={loaderData.publico} />
            </Section>
          )}

          {count?.origens && (
            <Section
              id="origens"
              className="scroll-mt-20"
              titulo="Origem das visitas"
              descricao="Sites de origem das visitas e pedidos de arquivos (prévias, sitemaps, feeds, downloads) nos últimos 30 dias."
            >
              <OriginsBoard origins={count.origens} />
            </Section>
          )}

          {/* ---------------------------------------------------------------- technology */}
          <Chapter number={4} titulo="Tecnologia" />
          <Section id="arquitetura" className="scroll-mt-20" titulo="Arquitetura" descricao="O caminho de um dado, da Câmara até esta página.">
            <ol className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {FLOW.map((f, i) => (
                <li key={f.titulo} className="relative rounded-lg border border-slate-200 bg-white/60 p-4 dark:border-slate-700 dark:bg-slate-900/40">
                  <div className="flex items-center justify-between">
                    <span className="grid size-10 place-items-center rounded-lg bg-marca-100 text-marca-700 dark:bg-marca-900/60 dark:text-marca-300">
                      <f.icone className="size-5" />
                    </span>
                    <span className="suave font-mono text-xs tabular-nums">{String(i + 1).padStart(2, "0")}</span>
                  </div>
                  <div className="mt-3 text-sm font-semibold">{f.titulo}</div>
                  <p className="suave mt-1 text-xs leading-snug">{f.texto}</p>
                </li>
              ))}
            </ol>
          </Section>

          <Section id="tecnologias" className="scroll-mt-20" titulo="Tecnologias">
            <div className="grid gap-6 md:grid-cols-2">
              {(
                [
                  ["Backend", STACK.slice(0, 5)],
                  ["Frontend", STACK.slice(5)],
                ] as const
              ).map(([group, items]) => (
                <div key={group}>
                  <h3 className="rotulo mb-2">{group}</h3>
                  <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                    {items.map(([name, role]) => (
                      <li key={name} className="flex items-baseline justify-between gap-3 px-3 py-2">
                        <span className="text-sm font-semibold">{name}</span>
                        <span className="suave text-right text-xs">{role}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
            <div className="mt-6 flex flex-wrap gap-2">
              {publicApi && (
                <>
                  <a href={`${publicApi}/swagger-ui.html`} target="_blank" rel="noreferrer" className="botao">
                    Documentação da API (Swagger) <IconExternal className="size-3" />
                  </a>
                  <a href={`${publicApi}/v3/api-docs`} target="_blank" rel="noreferrer" className="botao">
                    Especificação OpenAPI <IconExternal className="size-3" />
                  </a>
                </>
              )}
              {root?.repositorio && (
                <a href={root.repositorio} target="_blank" rel="noreferrer" className="botao">
                  <IconGithub /> Código-fonte
                </a>
              )}
            </div>
          </Section>

          <Section id="decisoes" className="scroll-mt-20" titulo="Decisões técnicas">
            <ol className="grid gap-3 sm:grid-cols-2 2xl:grid-cols-4">
              {DECISIONS.map((d, i) => (
                <li key={d.titulo} className="rounded-lg border border-slate-200 p-4 dark:border-slate-700">
                  <div className="suave font-mono text-xs tabular-nums">{String(i + 1).padStart(2, "0")}</div>
                  <h3 className="mt-1 text-sm font-semibold">{d.titulo}</h3>
                  <p className="suave mt-1 text-sm leading-snug">{d.texto}</p>
                </li>
              ))}
            </ol>
          </Section>
        </div>

        <aside className="hidden xl:col-span-3 xl:block">
          <PageSummary groups={groups} shape="coluna" />
        </aside>
      </div>
    </>
  );
}

/** Opening of a page chapter: number and title, with a rule running to the margin. */
function Chapter({ number: n, titulo: title }: { number: number; titulo: string }) {
  return (
    <div className="flex items-center gap-3 pt-3" aria-hidden="true">
      <span className="font-mono text-xs text-marca-700 tabular-nums dark:text-marca-400">{String(n).padStart(2, "0")}</span>
      <span className="text-xs font-semibold tracking-widest text-slate-900 uppercase dark:text-slate-100">{title}</span>
      <span className="h-px flex-1 bg-slate-300 dark:bg-slate-700" />
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
