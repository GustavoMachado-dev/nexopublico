import { Fragment } from "react";
import { Link, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/sobre";
import type { loader as rootLoader } from "~/root";
import { IconeExterno, IconeGithub } from "~/components/icones";
import { CartaoFonte } from "~/components/fonte";
import { QuadroOrigens, QuadroPublico, QuadroVisitas } from "~/components/visitas";
import { Secao, TituloPagina } from "~/components/ui";
import { publico, situacaoDados, situacaoFonte, visitas } from "~/server/referencias.server";
import { config } from "~/lib/config.server";
import { instante, numero } from "~/lib/formato";
import { DEFINICOES, RESSALVAS_GERAIS } from "~/lib/metricas";
import { nomeRecurso } from "~/lib/recursos";
import { MetaPagina } from "~/components/compartilhamento";

export async function loader({ request }: Route.LoaderArgs) {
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

const FLUXO = [
  { titulo: "Câmara dos Deputados", texto: "Arquivos anuais em massa (CSV/JSON) e a API REST de Dados Abertos." },
  { titulo: "Ingestão", texto: "Download, hash do arquivo (pula se não mudou), COPY para tabelas de carga e scripts SQL." },
  { titulo: "PostgreSQL", texto: "Núcleo normalizado (core) e tabelas de resumo (leitura) prontas para consulta." },
  { titulo: "Análise em memória", texto: "Matriz de votos por legislatura: proximidade, fidelidade e coesão." },
  { titulo: "API REST", texto: "Java 21 e Spring Boot 4: validação, limite de requisições, cache e OpenAPI." },
  { titulo: "Este site", texto: "React Router 8 com renderização no servidor e Tailwind CSS 4." },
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

  return (
    <>
      <MetaPagina titulo="Sobre o projeto" />
      <TituloPagina
        sobretitulo="Projeto independente"
        titulo="Sobre o projeto"
        descricao="Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico."
      />

      <div className="space-y-6">
        <div className="grid gap-6 lg:grid-cols-2">
          <Secao titulo="Objetivo">
            <p className="text-sm leading-relaxed">
              Reunir numa base consultável os dados que a Câmara dos Deputados já publica: despesas da cota parlamentar, votos,
              proposições, tramitações e presenças. Na origem, esses dados ficam distribuídos em dezenas de endpoints e arquivos
              anuais, com identificadores diferentes entre si, o que dificulta cruzá-los.
            </p>
          </Secao>
          <Secao titulo="Critérios">
            <p className="text-sm leading-relaxed">
              Cada métrica segue uma regra descrita nesta página e é apresentada com a mediana da Câmara como referência, a fonte e
              as ressalvas. Os textos descrevem o que foi registrado, sem avaliar deputados ou partidos, e nenhuma cor representa
              partido. O projeto não tem vínculo com a Câmara dos Deputados.
            </p>
          </Secao>
        </div>

        <Secao titulo="Metodologia" descricao="Como cada métrica é calculada." id="metodologia">
          <dl className="grid gap-x-8 gap-y-5 md:grid-cols-2">
            {Object.entries(DEFINICOES).map(([chave, d]) => (
              <div key={chave}>
                <dt className="font-semibold">{d.titulo}</dt>
                <dd className="mt-1 text-sm leading-relaxed">{d.definicao}</dd>
                {"ressalvas" in d && d.ressalvas && (
                  <dd className="suave mt-1 text-xs">
                    {(d.ressalvas as string[]).join(" ")}
                  </dd>
                )}
              </div>
            ))}
          </dl>
          <div className="mt-6 rounded-lg bg-amber-50 p-4 text-sm text-amber-900 dark:bg-amber-950/40 dark:text-amber-200">
            <div className="font-semibold">Ressalvas gerais</div>
            <ul className="mt-1 list-disc pl-5">
              {RESSALVAS_GERAIS.map((r) => (
                <li key={r}>{r}</li>
              ))}
              <li>Um gasto “acima do padrão” indica um valor incomum para a categoria, não uma irregularidade.</li>
            </ul>
          </div>
        </Secao>

        <Secao
          id="fonte"
          titulo="Situação da fonte"
          descricao="Disponibilidade da fonte e situação das atualizações."
        >
          {fonte ? <CartaoFonte fonte={fonte} /> : <p className="suave text-sm">A situação da fonte está indisponível agora.</p>}
        </Secao>

        <Secao id="visitas" titulo="Visitas ao site" descricao={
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
          <Secao id="publico" titulo="Público cadastrado">
            <QuadroPublico publico={loaderData.publico} />
          </Secao>
        )}

        {contagem?.origens && (
          <Secao
            id="origens"
            titulo="De onde vêm as visitas"
            descricao="Sites de origem das visitas e pedidos de arquivos (prévias, sitemaps, feeds, downloads) nos últimos 30 dias."
          >
            <QuadroOrigens origens={contagem.origens} />
          </Secao>
        )}

        <Secao
          titulo="Fontes e atualização dos dados"
          descricao={
            <>
              Todos os dados vêm do portal de{" "}
              <a href="https://dadosabertos.camara.leg.br/" target="_blank" rel="noreferrer" className="link">
                Dados Abertos da Câmara dos Deputados
              </a>
              .
            </>
          }
        >
          {situacao ? (
            <>
              <dl className="mb-5 grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
                {(
                  [
                    ["Deputados", situacao.totais.deputados],
                    ["Proposições", situacao.totais.proposicoes],
                    ["Votações", situacao.totais.votacoes],
                    ["Votos", situacao.totais.votos],
                    ["Despesas", situacao.totais.despesas],
                    ["Eventos", situacao.totais.eventos],
                  ] as const
                ).map(([rotulo, valor]) => (
                  <div key={rotulo} className="rounded-lg border border-slate-200 p-3 dark:border-slate-800">
                    <dt className="suave text-xs">{rotulo}</dt>
                    <dd className="text-lg font-semibold tabular-nums">{numero(valor)}</dd>
                  </div>
                ))}
              </dl>
              <table className="w-full text-sm">
                <thead>
                  <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
                    <th className="py-2 font-medium">Conjunto</th>
                    <th className="py-2 font-medium">Anos na base</th>
                    <th className="py-2 text-right font-medium">Última atualização</th>
                  </tr>
                </thead>
                <tbody>
                  {[...ultimas.entries()].map(([recurso, u]) => (
                    <tr key={recurso} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                      <td className="py-2">{nomeRecurso(recurso)}</td>
                      <td className="py-2 tabular-nums">{u.anos.length ? `${Math.min(...u.anos)}–${Math.max(...u.anos)}` : "cadastro"}</td>
                      <td className="py-2 text-right tabular-nums">{instante(u.concluidaEm)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          ) : (
            <p className="suave text-sm">A situação das cargas está indisponível agora.</p>
          )}
          <p className="suave mt-4 text-xs">
            Fora do escopo: Senado, dados eleitorais (TSE) e emendas orçamentárias. Um dado corrigido pela Câmara aparece aqui na próxima
            carga.
          </p>
        </Secao>

        <Secao titulo="Arquitetura" descricao="O caminho de um dado, da Câmara até esta página.">
          <ol className="grid gap-2 md:grid-cols-[repeat(11,auto)] md:items-stretch">
            {FLUXO.map((f, i) => (
              <Fragment key={f.titulo}>
                <li className="rounded-lg border border-destaque-200 bg-destaque-50/60 p-3 dark:border-destaque-900 dark:bg-destaque-950/40">
                  <div className="text-sm font-semibold">{f.titulo}</div>
                  <p className="suave mt-1 text-xs leading-snug">{f.texto}</p>
                </li>
                {i < FLUXO.length - 1 && (
                  <li aria-hidden="true" className="suave flex items-center justify-center text-lg">
                    <span className="md:hidden">↓</span>
                    <span className="hidden md:inline">→</span>
                  </li>
                )}
              </Fragment>
            ))}
          </ol>
        </Secao>

        <Secao titulo="Tecnologias">
          <ul className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
            {STACK.map(([nome, papel]) => (
              <li key={nome} className="rounded-lg border border-slate-200 px-3 py-2 dark:border-slate-800">
                <div className="text-sm font-semibold">{nome}</div>
                <div className="suave text-xs">{papel}</div>
              </li>
            ))}
          </ul>
          <div className="mt-4 flex flex-wrap gap-2">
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

        <Secao titulo="Decisões técnicas">
          <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {DECISOES.map((d) => (
              <li key={d.titulo} className="rounded-lg border border-slate-200 p-4 dark:border-slate-800">
                <h3 className="text-sm font-semibold">{d.titulo}</h3>
                <p className="suave mt-1 text-sm leading-snug">{d.texto}</p>
              </li>
            ))}
          </ul>
        </Secao>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
