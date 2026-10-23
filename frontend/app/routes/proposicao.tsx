import { useState } from "react";
import { Link } from "react-router";
import type { Route } from "./+types/proposicao";
import { AguardandoCamara } from "~/components/estados";
import { BotaoSeguir } from "~/components/conta";
import { LinkRelatorio } from "~/components/relatorio";
import { IconeDocumento, IconeExterno } from "~/components/icones";
import { ComoCalculamos, Secao, Selo, SeloResultado, TituloPagina } from "~/components/ui";
import { estaSeguindo } from "~/lib/conta.server";
import { buscarProposicao } from "~/server/proposicoes.server";
import { data, dataHora, numero } from "~/lib/formato";
import { etapasDaProposicao, veioDoSenado } from "~/lib/etapas";
import { LinhaDoTempo } from "~/components/proposicao";
import type { ProposicaoDetalhe } from "~/types/proposicoes";
import { idDaRota, linkExterno } from "~/lib/url";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { previaProposicao } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const [resultado, seguindo] = await Promise.all([buscarProposicao(request, id), estaSeguindo(request, "PROPOSICAO", id)]);
  return { resultado, seguindo, tentativa: Date.now() };
}

const TRAMITACOES_INICIAIS = 12;

export default function ProposicaoPagina({ loaderData }: Route.ComponentProps) {
  const { resultado, seguindo, tentativa } = loaderData;
  if (resultado.carregando) {
    return (
      <>
        <MetaPagina titulo="Buscando na Câmara" indexar={false} />
        <AguardandoCamara key={tentativa} segundos={resultado.tentarEmSegundos} mensagem={resultado.mensagem} />
      </>
    );
  }
  return <Detalhe p={resultado.dados} seguindo={seguindo} />;
}

function Detalhe({ p, seguindo }: { p: ProposicaoDetalhe; seguindo: boolean | null }) {
  const [todas, setTodas] = useState(false);
  const tramitacoes = todas ? p.tramitacoes : p.tramitacoes.slice(0, TRAMITACOES_INICIAIS);
  const proponentes = p.autores.filter((a) => a.proponente);
  const etapas = etapasDaProposicao(p.siglaTipo, p.situacao, p.orgaoAtual?.sigla ?? null, veioDoSenado(p.autores));
  const outros = p.autores.filter((a) => !a.proponente);

  return (
    <>
      <MetaPagina titulo={p.titulo} descricao={p.ementa} imagem={imagemPrevia("proposicoes", p.id, previaProposicao(p))} />
      <TituloPagina
        sobretitulo={p.tipo ?? p.siglaTipo}
        titulo={p.titulo}
        descricao={p.ementa}
        voltar={{ href: "/proposicoes", texto: "Proposições" }}
        acoes={
          <>
            <LinkRelatorio recortes={[`proposicao:${p.id}`]} />
            <BotaoSeguir tipo="PROPOSICAO" alvo={p.id} seguindo={seguindo} descricao="Receber por e-mail as tramitações e as votações desta proposição." />
            {linkExterno(p.urlInteiroTeor) && (
              <a href={linkExterno(p.urlInteiroTeor)} target="_blank" rel="noreferrer" className="botao">
                <IconeDocumento /> Inteiro teor <IconeExterno className="size-3" />
              </a>
            )}
          </>
        }
      />

      {/* Conteúdo 9 + identificação 3. */}
      <div className="grade-12">
        <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
          {etapas && (
            <Secao titulo="Etapa do processo legislativo">
              <LinhaDoTempo etapas={etapas} diasParada={p.diasSemMovimentacao} />
            </Secao>
          )}
          <Secao>
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <div className="rotulo">Situação atual</div>
                <div className="mt-1 text-lg font-semibold">{p.situacao ?? "Sem situação informada"}</div>
                {p.orgaoAtual && (
                  <div className="suave text-sm">
                    em{" "}
                    <Link to={`/orgaos/${p.orgaoAtual.id}`} className="link">
                      {p.orgaoAtual.sigla}
                    </Link>{" "}
                    — {p.orgaoAtual.nome}
                  </div>
                )}
              </div>
              {p.diasSemMovimentacao != null && (
                <div className="rounded-lg bg-slate-100 px-4 py-2 text-right dark:bg-slate-800">
                  <div className="flex items-center justify-end gap-1 text-sm">
                    Parada há <ComoCalculamos metrica="tramitacao" />
                  </div>
                  <div className="text-2xl font-semibold tabular-nums">{numero(p.diasSemMovimentacao)} dias</div>
                  <div className="suave text-xs">desde {data(p.ultimaTramitacao)}</div>
                </div>
              )}
            </div>
            {p.despacho && <p className="suave mt-3 text-sm">Último despacho: {p.despacho}</p>}
          </Secao>

          <Secao titulo="Tramitação" descricao="Da movimentação mais recente para a mais antiga.">
            {p.tramitacoes.length === 0 ? (
              <p className="suave text-sm">Sem tramitações registradas.</p>
            ) : (
              <>
                <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
                  {tramitacoes.map((t) => (
                    <li key={t.sequencia} className="mb-5 ml-5 last:mb-0">
                      <span className="absolute -left-[5px] mt-1.5 size-2.5 rounded-full bg-slate-400 dark:bg-slate-500" />
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <span className="font-medium tabular-nums">{dataHora(t.dataHora)}</span>
                        {t.orgao && <Selo>{t.orgao}</Selo>}
                        {t.tipo && <span className="suave">{t.tipo}</span>}
                      </div>
                      {t.despacho && <p className="mt-1 text-sm whitespace-pre-line">{t.despacho}</p>}
                      {t.situacao && <p className="suave mt-0.5 text-xs">Situação: {t.situacao}</p>}
                    </li>
                  ))}
                </ol>
                {p.tramitacoes.length > TRAMITACOES_INICIAIS && (
                  <button type="button" className="link mt-4 text-sm" onClick={() => setTodas((t) => !t)}>
                    {todas ? "Mostrar só as recentes" : `Mostrar todas as ${numero(p.tramitacoes.length)} movimentações`}
                  </button>
                )}
              </>
            )}
          </Secao>
        </div>

        <aside className="col-span-12 flex flex-col gap-6 xl:col-span-3">
          <Secao titulo="Identificação">
            <dl className="space-y-2 text-sm">
              <Dado rotulo="Apresentação">{dataHora(p.apresentacao)}</Dado>
              {p.regime && <Dado rotulo="Regime">{p.regime}</Dado>}
              {p.relator && (
                <Dado rotulo="Relator">
                  <Link to={`/deputados/${p.relator.id}`} className="link">
                    {p.relator.nome}
                  </Link>
                </Dado>
              )}
              {p.principal && (
                <Dado rotulo="Apensada a">
                  <Link to={`/proposicoes/${p.principal.id}`} className="link">
                    {p.principal.titulo}
                  </Link>
                </Dado>
              )}
              {p.apensadas > 0 && <Dado rotulo="Apensadas a esta">{numero(p.apensadas)}</Dado>}
            </dl>
            {p.temas.length > 0 && (
              <div className="mt-4 flex flex-wrap gap-1.5">
                {p.temas.map((t) => (
                  <Selo key={t} tom="destaque">
                    {t}
                  </Selo>
                ))}
              </div>
            )}
          </Secao>

          <Secao titulo={p.autores.length === 1 ? "Autor" : "Autores"}>
            <ul className="space-y-1.5 text-sm">
              {[...proponentes, ...outros].slice(0, 30).map((a, i) => (
                <li key={`${a.nome}-${i}`} className="flex items-start justify-between gap-2">
                  {a.deputadoId ? (
                    <Link to={`/deputados/${a.deputadoId}`} className="link">
                      {a.nome}
                    </Link>
                  ) : (
                    <span>{a.nome}</span>
                  )}
                  <span className="suave shrink-0 text-xs">{a.proponente ? "proponente" : (a.tipo?.toLowerCase() ?? "coautor")}</span>
                </li>
              ))}
            </ul>
            {p.autores.length > 30 && <p className="suave mt-2 text-xs">e mais {numero(p.autores.length - 30)} autores.</p>}
          </Secao>

          <Secao titulo="Votações">
            {p.votacoes.length === 0 ? (
              <p className="suave text-sm">Nenhuma votação registrada.</p>
            ) : (
              <ul className="space-y-3 text-sm">
                {p.votacoes.map((v) => (
                  <li key={v.id}>
                    <div className="suave mb-0.5 flex items-center gap-2 text-xs">
                      <span className="tabular-nums">{data(v.data)}</span> · {v.orgao} <SeloResultado resultado={v.resultado} />
                    </div>
                    <Link to={`/votacoes/${v.id}`} className="line-clamp-3 hover:underline">
                      {v.descricao}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </Secao>

          {p.palavrasChave.length > 0 && (
            <Secao titulo="Palavras-chave">
              <p className="suave text-sm">{p.palavrasChave.join(" · ")}</p>
            </Secao>
          )}
        </aside>
      </div>
      <ComoCitar titulo={p.titulo} recursos={[...FONTES.proposicoes, ...FONTES.votacoes]} />
    </>
  );
}

function Dado({ rotulo, children }: { rotulo: string; children: React.ReactNode }) {
  return (
    <div className="flex justify-between gap-3">
      <dt className="suave">{rotulo}</dt>
      <dd className="text-right">{children}</dd>
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
