/**
 * Legislative proposal page: summary, authors, stage of the legislative process and proceedings. A proposal not yet
 * in the database is requested from the Chamber, and the page waits for it.
 *
 * @module ~/routes/proposal
 * @layer presentation
 * @route /proposicoes/:id
 */
import { useEffect, useRef, useState } from "react";
import { Link, data as reply } from "react-router";
import type { Route } from "./+types/proposal";
import { AwaitingChamber, focusHeading } from "~/components/states";
import { FollowButton } from "~/components/account";
import { IconDocument, IconExternal } from "~/components/icons";
import { HowWeCalculate, Section, Badge, ResultBadge, PageTitle } from "~/components/ui";
import { isFollowing } from "~/lib/account.server";
import { fetchProposal } from "~/server/proposals.server";
import { data, dateTime, number } from "~/lib/format";
import { proposalSteps, cameFromSenate } from "~/lib/steps";
import { Timeline } from "~/components/proposal";
import type { LegislativeProposalDetail } from "~/types/proposals";
import { routeId, externalLink } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/sharing";
import { proposalPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const [result, following] = await Promise.all([fetchProposal(request, id), isFollowing(request, "PROPOSICAO", id)]);
  const page = { result, following, attempt: Date.now() };
  // Still waiting for the Chamber: the edge must not keep this page (lib/edge-cache.server.ts) until the next load.
  return result.loading ? reply(page, { headers: { "Cache-Control": "no-store" } }) : page;
}

export function headers({ loaderHeaders }: Route.HeadersArgs) {
  return loaderHeaders;
}

const INITIAL_PROCEEDINGS = 12;

export default function LegislativeProposalPage({ loaderData }: Route.ComponentProps) {
  const { result, following, attempt } = loaderData;
  const waited = useRef(false);
  // When the proposal arrives after the wait, the focus goes to its title, which a screen reader then reads.
  useEffect(() => {
    if (result.loading) waited.current = true;
    else if (waited.current) {
      waited.current = false;
      focusHeading();
    }
  }, [result.loading]);

  if (result.loading) {
    return (
      <>
        <PageMeta title="Buscando na Câmara" index={false} />
        <AwaitingChamber attempt={attempt} seconds={result.retryInSeconds} message={result.message} />
      </>
    );
  }

  return <Detail p={result.data} following={following} />;
}

interface DetailProps {
  p: LegislativeProposalDetail;
  following: boolean | null;
}

function Detail({ p, following }: DetailProps) {
  const [allItems, setAll] = useState(false);
  const proceedings = allItems ? p.tramitacoes : p.tramitacoes.slice(0, INITIAL_PROCEEDINGS);
  const proponents = p.autores.filter((a) => a.proponente);
  const steps = proposalSteps(p.siglaTipo, p.situacao, p.orgaoAtual?.sigla ?? null, cameFromSenate(p.autores));
  const others = p.autores.filter((a) => !a.proponente);

  return (
    <>
      <PageMeta title={p.titulo} description={p.ementa} image={previewImage("proposicoes", p.id, proposalPreview(p))} />
      <PageTitle
        overline={p.tipo ?? p.siglaTipo}
        title={p.titulo}
        description={p.ementa}
        goBack={{ href: "/proposicoes", text: "Proposições" }}
        actions={
          <>
            <FollowButton
              kind="PROPOSICAO"
              target={p.id}
              following={following}
              description="Acompanhar em Itens seguidos as tramitações e as votações desta proposição."
            />
            {externalLink(p.urlInteiroTeor) && (
              <a href={externalLink(p.urlInteiroTeor)} target="_blank" rel="noreferrer" className="btn">
                <IconDocument /> Inteiro teor <IconExternal className="size-3" />
                <span className="sr-only"> (abre em nova aba)</span>
              </a>
            )}
          </>
        }
      />

      {/* Content 9 + identification 3. */}
      <div className="grid-12">
        <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
          {steps && (
            <Section title="Etapa do processo legislativo">
              <Timeline steps={steps} stalledDays={p.diasSemMovimentacao} />
            </Section>
          )}
          <Section>
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <div className="label">Situação atual</div>
                <div className="mt-1 text-lg font-semibold">{p.situacao ?? "Sem situação informada"}</div>
                {p.orgaoAtual && (
                  <div className="muted text-sm">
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
                    Parada há <HowWeCalculate metric="tramitacao" />
                  </div>
                  <div className="text-2xl font-semibold tabular-nums">{number(p.diasSemMovimentacao)} dias</div>
                  <div className="muted text-xs">desde {data(p.ultimaTramitacao)}</div>
                </div>
              )}
            </div>
            {p.despacho && <p className="muted mt-3 text-sm">Último despacho: {p.despacho}</p>}
          </Section>

          <Section title="Tramitação" description="Da movimentação mais recente para a mais antiga.">
            {p.tramitacoes.length === 0 ? (
              <p className="muted text-sm">Sem tramitações registradas.</p>
            ) : (
              <>
                <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
                  {proceedings.map((t) => (
                    <li key={t.sequencia} className="mb-5 ml-5 last:mb-0">
                      <span className="absolute -left-[5px] mt-1.5 size-2.5 rounded-full bg-slate-400 dark:bg-slate-500" />
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <span className="font-medium tabular-nums">{dateTime(t.dataHora)}</span>
                        {t.orgao && <Badge>{t.orgao}</Badge>}
                        {t.tipo && <span className="muted">{t.tipo}</span>}
                      </div>
                      {t.despacho && <p className="mt-1 text-sm whitespace-pre-line">{t.despacho}</p>}
                      {t.situacao && <p className="muted mt-0.5 text-xs">Situação: {t.situacao}</p>}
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
          <Section title="Identificação">
            <dl className="space-y-2 text-sm">
              <Datum label="Apresentação">{dateTime(p.apresentacao)}</Datum>
              {p.regime && <Datum label="Regime">{p.regime}</Datum>}
              {p.relator && (
                <Datum label="Relator">
                  <Link to={`/deputados/${p.relator.id}`} className="link">
                    {p.relator.nome}
                  </Link>
                </Datum>
              )}
              {p.principal && (
                <Datum label="Apensada a">
                  <Link to={`/proposicoes/${p.principal.id}`} className="link">
                    {p.principal.titulo}
                  </Link>
                </Datum>
              )}
              {p.apensadas > 0 && <Datum label="Apensadas a esta">{number(p.apensadas)}</Datum>}
            </dl>
            {p.temas.length > 0 && (
              <div className="mt-4 flex flex-wrap gap-1.5">
                {p.temas.map((t) => (
                  <Badge key={t} tone="accent">
                    {t}
                  </Badge>
                ))}
              </div>
            )}
          </Section>

          <Section title={p.autores.length === 1 ? "Autor" : "Autores"}>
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
                  <span className="muted shrink-0 text-xs">{a.proponente ? "proponente" : (a.tipo?.toLowerCase() ?? "coautor")}</span>
                </li>
              ))}
            </ul>
            {p.autores.length > 30 && <p className="muted mt-2 text-xs">e mais {number(p.autores.length - 30)} autores.</p>}
          </Section>

          <Section title="Votações">
            {p.votacoes.length === 0 ? (
              <p className="muted text-sm">Nenhuma votação registrada.</p>
            ) : (
              <ul className="space-y-3 text-sm">
                {p.votacoes.map((v) => (
                  <li key={v.id}>
                    <div className="muted mb-0.5 flex items-center gap-2 text-xs">
                      <span className="tabular-nums">{data(v.data)}</span> · {v.orgao} <ResultBadge result={v.resultado} />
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
            <Section title="Palavras-chave">
              <p className="muted text-sm">{p.palavrasChave.join(" · ")}</p>
            </Section>
          )}
        </aside>
      </div>
      <HowToCite title={p.titulo} resources={[...SOURCES.proposicoes, ...SOURCES.votacoes]} />
    </>
  );
}

interface DatumProps {
  label: string;
  children: React.ReactNode;
}

function Datum({ label, children }: DatumProps) {
  return (
    <div className="flex justify-between gap-3">
      <dt className="muted">{label}</dt>
      <dd className="text-right">{children}</dd>
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
