import { Suspense } from "react";
import { Await, Form, Link, Outlet, useLocation, useSearchParams, type ShouldRevalidateFunctionArgs } from "react-router";
import type { Route } from "./+types/deputado";
import { Avatar } from "~/components/deputado";
import { ErroRota } from "~/components/estados";
import { IconeExterno } from "~/components/icones";
import { Abas, CartaoMetrica, Esqueleto, Selo, ValorIndicador, baseIndicador } from "~/components/ui";
import { buscarDeputado, buscarSemelhantes } from "~/server/deputados.server";
import { referencias } from "~/server/referencias.server";
import { data, moedaCompacta, nomeDeputado, numero, partidoUf, percentual } from "~/lib/formato";
import { seMudou } from "~/lib/revalidacao";
import { idDaRota, inteiro } from "~/lib/url";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const legislatura = inteiro(new URL(request.url).searchParams.get("legislatura"));

  // A lista de semelhantes depende da matriz de votos (pode demorar na primeira vez): chega depois.
  const semelhantes = buscarSemelhantes(request, id, legislatura ?? null, 6);
  semelhantes.catch(() => {});
  const [perfil, refs] = await Promise.all([buscarDeputado(request, id, legislatura), referencias(request)]);

  // Legislaturas do deputado que existem na base (para o seletor).
  const legislaturas = refs.legislaturas
    .map((l) => l.id)
    .filter((l) => l >= (perfil.legislaturaInicial ?? perfil.legislatura) && l <= (perfil.legislaturaFinal ?? perfil.legislatura));

  return { perfil, semelhantes, legislaturas };
}

export function shouldRevalidate(args: ShouldRevalidateFunctionArgs) {
  return seMudou(args, ["legislatura"]);
}

export default function Deputado({ loaderData }: Route.ComponentProps) {
  const { perfil: p, semelhantes, legislaturas } = loaderData;
  const m = p.metricas;
  const camara = p.comparacao.camara;
  const partido = p.comparacao.partido;
  const mandato = p.mandatoAtual;
  const siglaPartido = mandato?.partido ?? "partido";
  const periodo = `${p.legislatura}ª legislatura`;
  const { pathname } = useLocation();
  const [busca] = useSearchParams();
  const sufixo = busca.get("legislatura") ? `?legislatura=${busca.get("legislatura")}` : "";
  const base = `/deputados/${p.id}`;
  const taxaLei = m.proposicoesApresentadas > 0 ? (m.proposicoesTransformadas / m.proposicoesApresentadas) * 100 : null;

  const comparar = (camaraValor: string, partidoValor: string | null) => [
    { rotulo: "Mediana da Câmara", valor: camaraValor },
    ...(partidoValor != null ? [{ rotulo: `Mediana do ${siglaPartido}`, valor: partidoValor }] : []),
  ];

  return (
    <>
      <title>{`${p.nome} (${partidoUf({ partido: mandato?.partido ?? null, uf: mandato?.uf ?? null })}) — NexoPúblico`}</title>
      <meta name="description" content={`Gastos, votos, proposições e atuação de ${p.nome} na ${periodo}.`} />

      <div className="mb-6 flex flex-col gap-5 sm:flex-row sm:items-start">
        <Avatar nome={p.nome} urlFoto={p.urlFoto} tamanho="g" />
        <div className="min-w-0 flex-1">
          <Link to="/deputados" className="suave text-sm hover:underline">
            Deputados
          </Link>
          <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl">{p.nome}</h1>
          <div className="mt-1 flex flex-wrap items-center gap-2 text-sm">
            {mandato && (
              <span className="font-medium">
                {mandato.partido ?? "Sem partido"} · {mandato.uf}
              </span>
            )}
            {mandato?.situacao && <Selo tom={mandato.situacao === "Exercício" ? "destaque" : "neutro"}>{mandato.situacao}</Selo>}
            {mandato?.condicao && <Selo>{mandato.condicao}</Selo>}
            {p.falecimento && <Selo>Falecido em {data(p.falecimento)}</Selo>}
          </div>
          <p className="suave mt-1 text-sm">
            {p.nomeCivil && <>Nome civil: {p.nomeCivil}. </>}
            {p.naturalidade?.municipio && (
              <>
                Natural de {p.naturalidade.municipio}
                {p.naturalidade.uf && `-${p.naturalidade.uf}`}.{" "}
              </>
            )}
            {p.legislaturaInicial && p.legislaturaInicial < p.legislatura && <>Na Câmara desde a {p.legislaturaInicial}ª legislatura.</>}
          </p>
          <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-sm">
            {p.email && (
              <a href={`mailto:${p.email}`} className="link">
                {p.email}
              </a>
            )}
            {p.website && <LinkExterno href={p.website}>Site</LinkExterno>}
            {p.redesSociais.map((r) => (
              <LinkExterno key={r} href={r}>
                {nomeRede(r)}
              </LinkExterno>
            ))}
            <LinkExterno href={`https://www.camara.leg.br/deputados/${p.id}`}>Página na Câmara</LinkExterno>
          </div>
        </div>
        <div className="flex flex-wrap items-end gap-2 sm:flex-col">
          <Link to={`/deputados/comparar?ids=${p.id}`} className="botao-primario">
            Comparar com outro deputado
          </Link>
          {legislaturas.length > 1 && (
            <Form method="get" action={pathname} className="flex items-center gap-2 text-sm">
              <label htmlFor="legislatura" className="suave">
                Legislatura
              </label>
              <select
                id="legislatura"
                name="legislatura"
                defaultValue={p.legislatura}
                className="campo py-1"
                onChange={(e) => e.currentTarget.form?.requestSubmit()}
              >
                {legislaturas.map((l) => (
                  <option key={l} value={l}>
                    {l}ª
                  </option>
                ))}
              </select>
              <noscript>
                <button className="botao">Ver</button>
              </noscript>
            </Form>
          )}
        </div>
      </div>

      <section aria-label="Métricas" className="mb-8 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        <CartaoMetrica
          rotulo="Gasto da cota"
          valor={moedaCompacta(m.gasto)}
          detalhe={`${numero(m.lancamentos)} lançamentos na legislatura`}
          comparacoes={comparar(moedaCompacta(camara.gasto), partido ? moedaCompacta(partido.gasto) : null)}
          metrica="gasto"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo="Presença em votações"
          valor={<ValorIndicador indicador={m.presencaVotacoes} />}
          detalhe={baseIndicador(m.presencaVotacoes)}
          comparacoes={comparar(percentual(camara.presencaVotacoes), partido ? percentual(partido.presencaVotacoes) : null)}
          metrica="presencaVotacoes"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo="Fidelidade partidária"
          valor={<ValorIndicador indicador={m.fidelidadePartidaria} />}
          detalhe={baseIndicador(m.fidelidadePartidaria)}
          comparacoes={comparar(percentual(camara.fidelidadePartidaria), partido ? percentual(partido.fidelidadePartidaria) : null)}
          metrica="fidelidadePartidaria"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo="Alinhamento com o governo"
          valor={<ValorIndicador indicador={m.alinhamentoGoverno} />}
          detalhe={baseIndicador(m.alinhamentoGoverno)}
          comparacoes={comparar(percentual(camara.alinhamentoGoverno), partido ? percentual(partido.alinhamentoGoverno) : null)}
          metrica="alinhamentoGoverno"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo="Presença em reuniões"
          valor={<ValorIndicador indicador={m.presencaReunioes} />}
          detalhe={baseIndicador(m.presencaReunioes)}
          comparacoes={comparar(percentual(camara.presencaReunioes), partido ? percentual(partido.presencaReunioes) : null)}
          metrica="presencaReunioes"
          periodo={periodo}
        />
        <CartaoMetrica
          rotulo="Proposições apresentadas"
          valor={numero(m.proposicoesApresentadas)}
          detalhe={`${numero(m.proposicoesTransformadas)} viraram lei${taxaLei != null ? ` (${percentual(taxaLei)})` : ""}`}
          comparacoes={comparar(numero(camara.proposicoesApresentadas), partido ? numero(partido.proposicoesApresentadas) : null)}
          metrica="proposicoesApresentadas"
          periodo={periodo}
        />
      </section>

      <Abas
        abas={[
          { href: base + sufixo, titulo: "Gastos", ativa: pathname === base },
          { href: `${base}/votacoes${sufixo}`, titulo: "Votações", ativa: pathname.endsWith("/votacoes") },
          { href: `${base}/proposicoes${sufixo}`, titulo: "Proposições", ativa: pathname.endsWith("/proposicoes") },
          { href: `${base}/atuacao${sufixo}`, titulo: `Atuação`, ativa: pathname.endsWith("/atuacao") },
          { href: `${base}/trajetoria${sufixo}`, titulo: "Trajetória", ativa: pathname.endsWith("/trajetoria") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>

      <section className="cartao mt-8 p-5" aria-labelledby="semelhantes">
        <h2 id="semelhantes" className="font-semibold">
          Deputados que mais votam parecido
        </h2>
        <p className="suave mb-4 text-sm">Concordância nas votações nominais do Plenário em que os dois votaram Sim ou Não.</p>
        <Suspense fallback={<Esqueleto className="h-24" />}>
          <Await resolve={semelhantes} errorElement={<p className="suave text-sm">Não foi possível calcular agora.</p>}>
            {(lista) =>
              lista.length === 0 ? (
                <p className="suave text-sm">Sem votações suficientes em comum para comparar.</p>
              ) : (
                <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                  {lista.map((s) => (
                    <li key={s.deputado.id} className="flex items-center gap-3 rounded-lg border border-slate-100 p-3 dark:border-slate-800">
                      <div className="min-w-0 flex-1">
                        <Link to={`/deputados/${s.deputado.id}`} className="link block truncate">
                          {nomeDeputado(s.deputado)}
                        </Link>
                        <span className="suave text-xs">
                          {partidoUf(s.deputado) || "—"} · {numero(s.votacoesEmComum)} votações em comum
                        </span>
                      </div>
                      <div className="text-right">
                        <div className="font-semibold tabular-nums">
                          {s.concordancia == null ? <span className="suave text-sm font-normal">sem dados</span> : percentual(s.concordancia)}
                        </div>
                        <Link to={`/deputados/comparar?ids=${p.id}&ids=${s.deputado.id}`} className="link text-xs">
                          comparar
                        </Link>
                      </div>
                    </li>
                  ))}
                </ul>
              )
            }
          </Await>
        </Suspense>
      </section>
    </>
  );
}

function LinkExterno({ href, children }: { href: string; children: React.ReactNode }) {
  const url = /^https?:\/\//.test(href) ? href : `https://${href}`;
  return (
    <a href={url} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
      {children} <IconeExterno className="size-3" />
    </a>
  );
}

function nomeRede(url: string) {
  const host = url.replace(/^https?:\/\/(www\.)?/, "").split("/")[0].toLowerCase();
  if (host.includes("instagram")) return "Instagram";
  if (host.includes("facebook")) return "Facebook";
  if (host.includes("twitter") || host === "x.com") return "X (Twitter)";
  if (host.includes("youtube") || host.includes("youtu.be")) return "YouTube";
  if (host.includes("tiktok")) return "TikTok";
  if (host.includes("linkedin")) return "LinkedIn";
  return host;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
