import type { Route } from "./+types/votacao";
import { MetaPagina } from "~/components/compartilhamento";
import { MolduraIncorporada } from "~/components/incorporar";
import { PlacarVotacao, placarDaVotacao } from "~/components/votacao";
import { data } from "~/lib/formato";
import { ROTULO_RESULTADO, tituloVotacao } from "~/lib/votacao";
import { votacaoIncorporada } from "~/server/incorporar.server";

export async function loader({ params }: Route.LoaderArgs) {
  return { votacao: await votacaoIncorporada(params.id) };
}

export default function VotacaoIncorporada({ loaderData }: Route.ComponentProps) {
  const { votacao: v } = loaderData;
  const placar = placarDaVotacao(v);
  const nome = tituloVotacao(v.proposicao, v.proposicoesAfetadas);
  const titulo = nome.principal ?? `Votação ${v.id}`;
  const resultado = v.resultado ? ROTULO_RESULTADO[v.resultado].toLowerCase() : "sem resultado registrado";
  return (
    <>
      <MetaPagina titulo={`${titulo} — votação de ${data(v.data)}`} indexar={false} />
      <MolduraIncorporada
        titulo={`${titulo}: ${resultado}`}
        periodo={`${v.orgao?.nome ?? "Votação"} · ${data(v.data)}`}
        pagina={`/votacoes/${v.id}`}
      >
        {placar ? (
          <PlacarVotacao placar={placar} />
        ) : (
          <p className="text-sm">Votação simbólica: os deputados não registram voto individual, só o resultado é publicado.</p>
        )}
      </MolduraIncorporada>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
