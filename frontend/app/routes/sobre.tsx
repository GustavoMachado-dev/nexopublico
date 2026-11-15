import { Link, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/sobre";
import type { loader as rootLoader } from "~/root";
import {
  IconeAlerta,
  IconeBaixar,
  IconeBanco,
  IconeCodigo,
  IconeExterno,
  IconeGithub,
  IconeInstituicao,
  IconeLinkedin,
  IconeOk,
  IconeRede,
  IconeTela,
} from "~/components/icones";
import { SumarioPagina, type GrupoSumario } from "~/components/sumario";
import { CartaoFonte } from "~/components/fonte";
import { QuadroOrigens, QuadroPublico, QuadroVisitas } from "~/components/visitas";
import { Secao, TituloPagina } from "~/components/ui";
import { publico, situacaoDados, situacaoFonte, visitas } from "~/server/referencias.server";
import { config } from "~/lib/config.server";
import { data, instante, numero } from "~/lib/formato";
import { DEFINICOES, RESSALVAS_GERAIS } from "~/lib/metricas";
import { nomeRecurso } from "~/lib/recursos";
import { MetaPagina } from "~/components/compartilhamento";

export async function loader(_args: Route.LoaderArgs) {
  // A página continua útil sem a situação dos dados ou da fonte.
  const [situacao, fonte, contagem, cadastrados] = await Promise.allSettled([
    situacaoDados(),
    situacaoFonte(),
    visitas(),
    config.contas ? publico() : Promise.reject(),
  ]);
  return {
    publico: cadastrados.status === "fulfilled" ? cadastrados.value : null,
    situacao: situacao.status === "fulfilled" ? situacao.value : null,
    fonte: fonte.status === "fulfilled" ? fonte.value : null,
    visitas: contagem.status === "fulfilled" ? contagem.value : null,
  };
}

/** Quem desenvolve o projeto. linkedin null: o botão não aparece. */
const AUTOR = {
  nome: "Gustavo Machado",
  local: "Porto Alegre, RS",
  foto: "/autor/gustavo-machado.webp",
  github: "https://github.com/GustavoMachado-dev",
  linkedin: "https://www.linkedin.com/in/gustavomachado-dev/" as string | null,
};

const FLUXO = [
  { icone: IconeInstituicao, titulo: "Câmara dos Deputados", texto: "Arquivos anuais em massa (CSV/JSON) e a API REST de Dados Abertos." },
  { icone: IconeBaixar, titulo: "Ingestão", texto: "Download, hash do arquivo (pula se não mudou), COPY para tabelas de carga e scripts SQL." },
  { icone: IconeBanco, titulo: "PostgreSQL", texto: "Núcleo normalizado (core) e tabelas de resumo (leitura) prontas para consulta." },
  { icone: IconeRede, titulo: "Análise em memória", texto: "Matriz de votos por legislatura: proximidade, fidelidade e coesão." },
  { icone: IconeCodigo, titulo: "API REST", texto: "Java 21 e Spring Boot 4: validação, limite de requisições, cache e OpenAPI." },
  { icone: IconeTela, titulo: "Este site", texto: "React Router 8 com renderização no servidor e Tailwind CSS 4." },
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

const DECISOES = [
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

/** Conjuntos que a tabela de atualização mostra (os demais são partes deles). */
const RECURSOS_EXIBIDOS = new Set([
  "deputados", "despesas", "votacoes", "votacoes_votos", "proposicoes", "proposicoes_tramitacoes", "eventos", "frentes",
  "orgaos", "partidos",
]);

export default function Sobre({ loaderData }: Route.ComponentProps) {
  const { situacao, fonte, visitas: contagem } = loaderData;
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  const apiPublica = raiz?.apiPublica;

  const ultimas = new Map<string, { anos: number[]; concluidaEm: string | null }>();
  for (const c of situacao?.cargas ?? []) {
    if (!RECURSOS_EXIBIDOS.has(c.recurso)) continue;
    const atual = ultimas.get(c.recurso) ?? { anos: [], concluidaEm: null };
    if (c.ano != null) atual.anos.push(c.ano);
    if (c.concluidaEm && (!atual.concluidaEm || c.concluidaEm > atual.concluidaEm)) atual.concluidaEm = c.concluidaEm;
    ultimas.set(c.recurso, atual);
  }
  const ultimaCarga = [...ultimas.values()].reduce<string | null>((m, u) => (u.concluidaEm && (!m || u.concluidaEm > m) ? u.concluidaEm : m), null);

  const totais = situacao?.totais;
  const anosBase = [...ultimas.values()].flatMap((u) => u.anos);

  const grupos: GrupoSumario[] = [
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
        ...(contagem?.origens ? [{ id: "origens", titulo: "Origem das visitas" }] : []),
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
      <MetaPagina titulo="Sobre o projeto" />
      <TituloPagina
        sobretitulo="Projeto independente"
        titulo="Sobre o projeto"
        descricao="Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico."
      />

      <div className="grade-12">
        <div className="col-span-12 space-y-9 xl:col-span-9">
          <SumarioPagina grupos={grupos} forma="linha" />

          {/* ---------------------------------------------------------------- projeto */}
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
                      <IconeOk className="mt-0.5 size-4 shrink-0 text-marca-600 dark:text-marca-400" />
                      {c}
                    </li>
                  ))}
                </ul>
              </div>
            </div>
            {totais && (
              <dl className="grid grid-cols-2 border-t border-slate-200 bg-slate-50/70 sm:grid-cols-3 lg:grid-cols-6 dark:border-slate-700 dark:bg-slate-900/40">
                {(
                  [
                    ["Deputados", totais.deputados],
                    ["Proposições", totais.proposicoes],
                    ["Votações", totais.votacoes],
                    ["Votos", totais.votos],
                    ["Despesas", totais.despesas],
                    ["Eventos", totais.eventos],
                  ] as const
                ).map(([rotulo, valor]) => (
                  <div key={rotulo} className="px-6 py-4">
                    <dt className="suave text-xs">{rotulo}</dt>
                    <dd className="text-xl font-semibold tracking-tight tabular-nums">{numero(valor)}</dd>
                  </div>
                ))}
              </dl>
            )}
          </section>

          <section id="autoria" className="cartao flex scroll-mt-20 flex-col gap-6 p-6 sm:flex-row sm:items-center lg:px-9">
            <img src={AUTOR.foto} alt="" width={96} height={96} className="size-20 shrink-0 rounded-full object-cover ring-4 ring-marca-100 dark:ring-marca-900/60" />
            <div className="min-w-0 flex-1">
              <h2 className="rotulo">Autoria</h2>
              <p className="mt-1 text-xl font-semibold tracking-tight">{AUTOR.nome}</p>
              <p className="suave mt-0.5 text-sm">
                Desenvolvimento e manutenção do NexoPúblico · {AUTOR.local}
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <a href={AUTOR.github} target="_blank" rel="noreferrer me" className="botao">
                <IconeGithub /> GitHub
              </a>
              {AUTOR.linkedin && (
                <a href={AUTOR.linkedin} target="_blank" rel="noreferrer me" className="botao">
                  <IconeLinkedin /> LinkedIn
                </a>
              )}
            </div>
          </section>

          {/* ---------------------------------------------------------------- métricas */}
          <Capitulo numero={1} titulo="Métricas" />
          <section id="metodologia" className="scroll-mt-20">
            <h3 className="mb-1 text-base font-semibold">Metodologia</h3>
            <p className="suave mb-4 text-sm">Como cada métrica é calculada.</p>
            <ul className="grid gap-3 md:grid-cols-2">
              {Object.entries(DEFINICOES).map(([chave, d]) => (
                <li key={chave} className="cartao flex flex-col p-4">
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
              <IconeAlerta className="size-4" /> Ressalvas gerais
            </h3>
            <ul className="mt-2 list-disc space-y-1 pl-5 marker:text-amber-500">
              {RESSALVAS_GERAIS.map((r) => (
                <li key={r}>{r}</li>
              ))}
              <li>Um gasto “acima do padrão” indica um valor incomum para a categoria, não uma irregularidade.</li>
            </ul>
          </section>

          {/* ---------------------------------------------------------------- dados */}
          <Capitulo numero={2} titulo="Dados" />
          <Secao
            id="atualizacao"
            className="scroll-mt-20"
            titulo="Fontes e atualização"
            descricao={
              <>
                Todos os dados vêm do portal de{" "}
                <a href="https://dadosabertos.camara.leg.br/" target="_blank" rel="noreferrer" className="link">
                  Dados Abertos da Câmara dos Deputados
                </a>
                {anosBase.length > 0 && (
                  <>
                    {" "}
                    e cobrem de {Math.min(...anosBase)} a {Math.max(...anosBase)}
                  </>
                )}
                .
              </>
            }
          >
            {situacao ? (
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
                    {[...ultimas.entries()].map(([recurso, u]) => (
                      <tr key={recurso} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
                        <td className="py-2 pr-3 font-medium">{nomeRecurso(recurso)}</td>
                        <td className="py-2 pr-3 tabular-nums">
                          {u.anos.length ? (
                            <span className="chip tabular-nums">{`${Math.min(...u.anos)}–${Math.max(...u.anos)}`}</span>
                          ) : (
                            <span className="suave">cadastro</span>
                          )}
                        </td>
                        <td className="py-2 text-right tabular-nums">{instante(u.concluidaEm)}</td>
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
          </Secao>

          <Secao titulo="Créditos da fonte" id="creditos" className="scroll-mt-20">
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
                  dadosabertos.camara.leg.br <IconeExterno className="size-3" />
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
                    https://dadosabertos.camara.leg.br/. Dados obtidos em {ultimaCarga ? data(ultimaCarga) : "—"}.
                  </p>
                </div>
                <div className="flex flex-wrap gap-2 pt-1">
                  <a href="https://dadosabertos.camara.leg.br/swagger/api.html" target="_blank" rel="noreferrer" className="botao">
                    Documentação da API da Câmara <IconeExterno className="size-3" />
                  </a>
                  <a href="https://dadosabertos.camara.leg.br/swagger/arquivos.html" target="_blank" rel="noreferrer" className="botao">
                    Arquivos em massa <IconeExterno className="size-3" />
                  </a>
                </div>
              </div>
            </div>
          </Secao>

          <Secao id="fonte" className="scroll-mt-20" titulo="Situação da fonte" descricao="Disponibilidade da fonte e situação das atualizações.">
            {fonte ? <CartaoFonte fonte={fonte} /> : <p className="suave text-sm">A situação da fonte está indisponível agora.</p>}
          </Secao>

          {/* ---------------------------------------------------------------- uso do site */}
          <Capitulo numero={3} titulo="Uso do site" />
          <Secao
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
            {contagem ? <QuadroVisitas visitas={contagem} /> : <p className="suave text-sm">A contagem de visitas está indisponível agora.</p>}
          </Secao>

          {loaderData.publico && (
            <Secao id="publico" className="scroll-mt-20" titulo="Público cadastrado">
              <QuadroPublico publico={loaderData.publico} />
            </Secao>
          )}

          {contagem?.origens && (
            <Secao
              id="origens"
              className="scroll-mt-20"
              titulo="Origem das visitas"
              descricao="Sites de origem das visitas e pedidos de arquivos (prévias, sitemaps, feeds, downloads) nos últimos 30 dias."
            >
              <QuadroOrigens origens={contagem.origens} />
            </Secao>
          )}

          {/* ---------------------------------------------------------------- tecnologia */}
          <Capitulo numero={4} titulo="Tecnologia" />
          <Secao id="arquitetura" className="scroll-mt-20" titulo="Arquitetura" descricao="O caminho de um dado, da Câmara até esta página.">
            <ol className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {FLUXO.map((f, i) => (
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
          </Secao>

          <Secao id="tecnologias" className="scroll-mt-20" titulo="Tecnologias">
            <div className="grid gap-6 md:grid-cols-2">
              {(
                [
                  ["Backend", STACK.slice(0, 5)],
                  ["Frontend", STACK.slice(5)],
                ] as const
              ).map(([grupo, itens]) => (
                <div key={grupo}>
                  <h3 className="rotulo mb-2">{grupo}</h3>
                  <ul className="divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                    {itens.map(([nome, papel]) => (
                      <li key={nome} className="flex items-baseline justify-between gap-3 px-3 py-2">
                        <span className="text-sm font-semibold">{nome}</span>
                        <span className="suave text-right text-xs">{papel}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
            <div className="mt-6 flex flex-wrap gap-2">
              {apiPublica && (
                <>
                  <a href={`${apiPublica}/swagger-ui.html`} target="_blank" rel="noreferrer" className="botao">
                    Documentação da API (Swagger) <IconeExterno className="size-3" />
                  </a>
                  <a href={`${apiPublica}/v3/api-docs`} target="_blank" rel="noreferrer" className="botao">
                    Especificação OpenAPI <IconeExterno className="size-3" />
                  </a>
                </>
              )}
              {raiz?.repositorio && (
                <a href={raiz.repositorio} target="_blank" rel="noreferrer" className="botao">
                  <IconeGithub /> Código-fonte
                </a>
              )}
            </div>
          </Secao>

          <Secao id="decisoes" className="scroll-mt-20" titulo="Decisões técnicas">
            <ol className="grid gap-3 sm:grid-cols-2 2xl:grid-cols-4">
              {DECISOES.map((d, i) => (
                <li key={d.titulo} className="rounded-lg border border-slate-200 p-4 dark:border-slate-700">
                  <div className="suave font-mono text-xs tabular-nums">{String(i + 1).padStart(2, "0")}</div>
                  <h3 className="mt-1 text-sm font-semibold">{d.titulo}</h3>
                  <p className="suave mt-1 text-sm leading-snug">{d.texto}</p>
                </li>
              ))}
            </ol>
          </Secao>
        </div>

        <aside className="hidden xl:col-span-3 xl:block">
          <SumarioPagina grupos={grupos} forma="coluna" />
        </aside>
      </div>
    </>
  );
}

/** Abertura de um capítulo da página: número e título, com um filete até a margem. */
function Capitulo({ numero: n, titulo }: { numero: number; titulo: string }) {
  return (
    <div className="flex items-center gap-3 pt-3" aria-hidden="true">
      <span className="font-mono text-xs text-marca-700 tabular-nums dark:text-marca-400">{String(n).padStart(2, "0")}</span>
      <span className="text-xs font-semibold tracking-widest text-slate-900 uppercase dark:text-slate-100">{titulo}</span>
      <span className="h-px flex-1 bg-slate-300 dark:bg-slate-700" />
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
