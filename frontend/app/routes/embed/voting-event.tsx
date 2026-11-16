import type { Route } from "./+types/voting-event";
import { PageMeta } from "~/components/sharing";
import { EmbeddedFrame } from "~/components/embed";
import { VotingScoreboard, votingScore } from "~/components/voting";
import { data } from "~/lib/format";
import { RESULT_LABEL, votingTitle } from "~/lib/voting";
import { embeddedVotingEvent } from "~/server/embed.server";

export async function loader({ params }: Route.LoaderArgs) {
  return { votacao: await embeddedVotingEvent(params.id) };
}

export default function EmbeddedVotingEvent({ loaderData }: Route.ComponentProps) {
  const { votacao: v } = loaderData;
  const score = votingScore(v);
  const name = votingTitle(v.proposicao, v.proposicoesAfetadas);
  const title = name.principal ?? `Votação ${v.id}`;
  const result = v.resultado ? RESULT_LABEL[v.resultado].toLowerCase() : "sem resultado registrado";
  return (
    <>
      <PageMeta titulo={`${title} — votação de ${data(v.data)}`} index={false} />
      <EmbeddedFrame
        titulo={`${title}: ${result}`}
        period={`${v.orgao?.nome ?? "Votação"} · ${data(v.data)}`}
        pagina={`/votacoes/${v.id}`}
      >
        {score ? (
          <VotingScoreboard score={score} />
        ) : (
          <p className="text-sm">Votação simbólica: os deputados não registram voto individual, só o resultado é publicado.</p>
        )}
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
