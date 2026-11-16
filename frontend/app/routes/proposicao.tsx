import { useState } from "react";
import { Link } from "react-router";
import type { Route } from "./+types/proposicao";
import { AwaitingChamber } from "~/components/estados";
import { FollowButton } from "~/components/conta";
import { ReportLink } from "~/components/relatorio";
import { IconDocument, IconExternal } from "~/components/icones";
import { HowWeCalculate, Section, Badge, ResultBadge, PageTitle } from "~/components/ui";
import { isFollowing } from "~/lib/conta.server";
import { fetchProposal } from "~/server/proposicoes.server";
import { data, dateTime, number } from "~/lib/formato";
import { proposalSteps, cameFromSenate } from "~/lib/etapas";
import { Timeline } from "~/components/proposicao";
import type { LegislativeProposalDetail } from "~/types/proposicoes";
import { routeId, externalLink } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { proposalPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const [result, following] = await Promise.all([fetchProposal(request, id), isFollowing(request, "PROPOSICAO", id)]);
  return { resultado: result, seguindo: following, tentativa: Date.now() };
}

const INITIAL_PROCEEDINGS = 12;

export default function LegislativeProposalPage({ loaderData }: Route.ComponentProps) {
  const { resultado: result, seguindo: following, tentativa: attempt } = loaderData;
  if (result.carregando) {
    return (
      <>
        <PageMeta titulo="Buscando na Câmara" indexar={false} />
        <AwaitingChamber key={attempt} segundos={result.tentarEmSegundos} mensagem={result.mensagem} />
      </>
    );
  }
  return <Detail p={result.dados} seguindo={following} />;
}

function Detail({ p, seguindo: following }: { p: LegislativeProposalDetail; seguindo: boolean | null }) {
  const [allItems, setAll] = useState(false);
  const proceedings = allItems ? p.tramitacoes : p.tramitacoes.slice(0, INITIAL_PROCEEDINGS);
  const proponents = p.autores.filter((a) => a.proponente);
  const steps = proposalSteps(p.siglaTipo, p.situacao, p.orgaoAtual?.sigla ?? null, cameFromSenate(p.autores));
  const others = p.autores.filter((a) => !a.proponente);

  return (
    <>
      <PageMeta titulo={p.titulo} descricao={p.ementa} imagem={previewImage("proposicoes", p.id, proposalPreview(p))} />
      <PageTitle
        sobretitulo={p.tipo ?? p.siglaTipo}
        titulo={p.titulo}
        descricao={p.ementa}
        voltar={{ href: "/proposicoes", texto: "Proposições" }}
        acoes={
          <>
            <ReportLink recortes={[`proposicao:${p.id}`]} />
            <FollowButton tipo="PROPOSICAO" alvo={p.id} seguindo={following} descricao="Receber por e-mail as tramitações e as votações desta proposição." />
            {externalLink(p.urlInteiroTeor) && (
              <a href={externalLink(p.urlInteiroTeor)} target="_blank" rel="noreferrer" className="botao">
                <IconDocument /> Inteiro teor <IconExternal className="size-3" />
              </a>
            )}
          </>
        }
      />

      {/* Content 9 + identification 3. */}
      <div className="grade-12">
        <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
          {steps && (
            <Section titulo="Etapa do processo legislativo">
              <Timeline etapas={steps} diasParada={p.diasSemMovimentacao} />
            </Section>
          )}
          <Section>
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
                    Parada há <HowWeCalculate metrica="tramitacao" />
                  </div>
                  <div className="text-2xl font-semibold tabular-nums">{number(p.diasSemMovimentacao)} dias</div>
                  <div className="suave text-xs">desde {data(p.ultimaTramitacao)}</div>
                </div>
              )}
            </div>
            {p.despacho && <p className="suave mt-3 text-sm">Último despacho: {p.despacho}</p>}
          </Section>

          <Section titulo="Tramitação" descricao="Da movimentação mais recente para a mais antiga.">
            {p.tramitacoes.length === 0 ? (
              <p className="suave text-sm">Sem tramitações registradas.</p>
            ) : (
              <>
                <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
                  {proceedings.map((t) => (
                    <li key={t.sequencia} className="mb-5 ml-5 last:mb-0">
                      <span className="absolute -left-[5px] mt-1.5 size-2.5 rounded-full bg-slate-400 dark:bg-slate-500" />
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <span className="font-medium tabular-nums">{dateTime(t.dataHora)}</span>
                        {t.orgao && <Badge>{t.orgao}</Badge>}
                        {t.tipo && <span className="suave">{t.tipo}</span>}
                      </div>
                      {t.despacho && <p className="mt-1 text-sm whitespace-pre-line">{t.despacho}</p>}
                      {t.situacao && <p className="suave mt-0.5 text-xs">Situação: {t.situacao}</p>}
                    </li>
                  ))}
                </ol>
                {p.tramitacoes.length > INITIAL_PROCEEDINGS && (
                  <button type="button" className="link mt-4 text-sm" onClick={() => setAll((t) => !t)}>
                    {allItems ? "Mostrar só as recentes" : `Mostrar todas as ${number(p.tramitacoes.length)} movimentações`}
                  </button>
                )}
              </>
            )}
          </Section>
        </div>

        <aside className="col-span-12 flex flex-col gap-6 xl:col-span-3">
          <Section titulo="Identificação">
            <dl className="space-y-2 text-sm">
              <Datum rotulo="Apresentação">{dateTime(p.apresentacao)}</Datum>
              {p.regime && <Datum rotulo="Regime">{p.regime}</Datum>}
              {p.relator && (
                <Datum rotulo="Relator">
                  <Link to={`/deputados/${p.relator.id}`} className="link">
                    {p.relator.nome}
                  </Link>
                </Datum>
              )}
              {p.principal && (
                <Datum rotulo="Apensada a">
                  <Link to={`/proposicoes/${p.principal.id}`} className="link">
                    {p.principal.titulo}
                  </Link>
                </Datum>
              )}
              {p.apensadas > 0 && <Datum rotulo="Apensadas a esta">{number(p.apensadas)}</Datum>}
            </dl>
            {p.temas.length > 0 && (
              <div className="mt-4 flex flex-wrap gap-1.5">
                {p.temas.map((t) => (
                  <Badge key={t} tom="destaque">
                    {t}
                  </Badge>
                ))}
              </div>
            )}
          </Section>

          <Section titulo={p.autores.length === 1 ? "Autor" : "Autores"}>
            <ul className="space-y-1.5 text-sm">
              {[...proponents, ...others].slice(0, 30).map((a, i) => (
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
            {p.autores.length > 30 && <p className="suave mt-2 text-xs">e mais {number(p.autores.length - 30)} autores.</p>}
          </Section>

          <Section titulo="Votações">
            {p.votacoes.length === 0 ? (
              <p className="suave text-sm">Nenhuma votação registrada.</p>
            ) : (
              <ul className="space-y-3 text-sm">
                {p.votacoes.map((v) => (
                  <li key={v.id}>
                    <div className="suave mb-0.5 flex items-center gap-2 text-xs">
                      <span className="tabular-nums">{data(v.data)}</span> · {v.orgao} <ResultBadge resultado={v.resultado} />
                    </div>
                    <Link to={`/votacoes/${v.id}`} className="line-clamp-3 hover:underline">
                      {v.descricao}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </Section>

          {p.palavrasChave.length > 0 && (
            <Section titulo="Palavras-chave">
              <p className="suave text-sm">{p.palavrasChave.join(" · ")}</p>
            </Section>
          )}
        </aside>
      </div>
      <HowToCite titulo={p.titulo} recursos={[...SOURCES.proposicoes, ...SOURCES.votacoes]} />
    </>
  );
}

function Datum({ rotulo: label, children }: { rotulo: string; children: React.ReactNode }) {
  return (
    <div className="flex justify-between gap-3">
      <dt className="suave">{label}</dt>
      <dd className="text-right">{children}</dd>
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
