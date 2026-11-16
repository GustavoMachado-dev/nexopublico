import type { Route } from "./+types/votacao";
import { PageMeta } from "~/components/compartilhamento";
import { EmbeddedFrame } from "~/components/incorporar";
import { VotingScoreboard, votingScore } from "~/components/votacao";
import { data } from "~/lib/formato";
import { RESULT_LABEL, votingTitle } from "~/lib/votacao";
import { embeddedVotingEvent } from "~/server/incorporar.server";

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
      <PageMeta titulo={`${title} — votação de ${data(v.data)}`} indexar={false} />
      <EmbeddedFrame
        titulo={`${title}: ${result}`}
        periodo={`${v.orgao?.nome ?? "Votação"} · ${data(v.data)}`}
        pagina={`/votacoes/${v.id}`}
      >
        {score ? (
          <VotingScoreboard placar={score} />
        ) : (
          <p className="text-sm">Votação simbólica: os deputados não registram voto individual, só o resultado é publicado.</p>
        )}
      </EmbeddedFrame>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
