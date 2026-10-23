import { useState } from "react";
import { Link } from "react-router";
import type { Route } from "./+types/atuacao";
import { Vazio } from "~/components/estados";
import { CartaoMetrica, Secao, Selo } from "~/components/ui";
import { buscarAtuacaoDeputado } from "~/server/deputados.server";
import { comCache } from "~/lib/cache-cliente";
import { data, numero } from "~/lib/formato";
import type { Atuacao } from "~/types/deputados";
import { idDaRota, inteiro } from "~/lib/url";
import { FONTES } from "~/lib/citacao";
import { ComoCitarDeputado } from "~/components/deputado";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const legislatura = inteiro(new URL(request.url).searchParams.get("legislatura"));
  return { atuacao: await buscarAtuacaoDeputado(request, id, legislatura) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputado/atuacao", args);

/** Cargos de direção primeiro; depois titulares e suplentes. */
const PESO_CARGO = (cargo: string | null) =>
  !cargo ? 9 : /presidente/i.test(cargo) && !/vice/i.test(cargo) ? 0 : /vice/i.test(cargo) ? 1 : /relator|coordenador/i.test(cargo) ? 2 : /titular/i.test(cargo) ? 3 : 4;

export default function AtuacaoDoDeputado({ loaderData }: Route.ComponentProps) {
  const { atuacao: a } = loaderData;
  const [mostrarEncerrados, setMostrarEncerrados] = useState(false);
  const atuais = a.orgaos.filter((o) => o.atual).sort((x, y) => PESO_CARGO(x.cargo) - PESO_CARGO(y.cargo));
  const encerrados = a.orgaos.filter((o) => !o.atual);
  const frentes = [...a.frentes].sort((x, y) => PESO_CARGO(x.cargo) - PESO_CARGO(y.cargo) || x.frente.titulo.localeCompare(y.frente.titulo));

  return (
    <div className="space-y-5">
      <div className="grade-12">
        <CartaoMetrica className="s3" rotulo="Comissões e órgãos atuais" valor={numero(atuais.length)} detalhe={`${numero(encerrados.length)} participações encerradas`} />
        <CartaoMetrica className="s3" rotulo="Frentes parlamentares" valor={numero(a.frentes.length)} detalhe={`${a.legislatura}ª legislatura`} />
        <CartaoMetrica className="s6" rotulo="Relatorias" valor={numero(a.relatorias)} detalhe="proposições em que foi designado relator" />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <Secao titulo="Comissões e órgãos" descricao="Cargo e período de cada participação.">
          {a.orgaos.length === 0 ? (
            <Vazio titulo="Sem participação registrada" sugestao={null} />
          ) : (
            <>
              <ListaOrgaos itens={atuais} />
              {encerrados.length > 0 && (
                <div className="mt-4 border-t border-slate-100 pt-3 dark:border-slate-800">
                  <button type="button" className="link text-sm" aria-expanded={mostrarEncerrados} onClick={() => setMostrarEncerrados((m) => !m)}>
                    {mostrarEncerrados ? "Esconder" : "Mostrar"} {numero(encerrados.length)} participações encerradas
                  </button>
                  {mostrarEncerrados && (
                    <div className="mt-3">
                      <ListaOrgaos itens={encerrados} />
                    </div>
                  )}
                </div>
              )}
            </>
          )}
        </Secao>

        <Secao titulo="Frentes parlamentares" descricao="Grupos temáticos de que o deputado é membro.">
          {frentes.length === 0 ? (
            <Vazio titulo="Não participa de frentes nesta legislatura" sugestao={null} />
          ) : (
            <ul className="max-h-[32rem] space-y-1.5 overflow-y-auto pr-1 text-sm">
              {frentes.map((f) => (
                <li key={f.frente.id} className="flex items-start justify-between gap-3">
                  <Link to={`/frentes/${f.frente.id}`} className="link">
                    {f.frente.titulo}
                  </Link>
                  {f.cargo && !/membro/i.test(f.cargo) && <Selo tom="destaque">{f.cargo}</Selo>}
                </li>
              ))}
            </ul>
          )}
        </Secao>
      </div>
      <ComoCitarDeputado assunto={`atuação na ${a.legislatura}ª legislatura`} recursos={[...FONTES.orgaos, ...FONTES.eventos, ...FONTES.frentes, ...FONTES.proposicoes]} efetivos={{ legislatura: a.legislatura }} />
    </div>
  );
}

function ListaOrgaos({ itens }: { itens: Atuacao["orgaos"] }) {
  return (
    <ul className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
      {itens.map((o, i) => (
        <li key={`${o.orgao.id}-${o.cargo}-${i}`} className="flex items-start justify-between gap-3 py-2">
          <div className="min-w-0">
            <Link to={`/orgaos/${o.orgao.id}`} className="link">
              {o.orgao.sigla}
            </Link>
            <p className="suave line-clamp-2 text-xs">{o.orgao.nome}</p>
          </div>
          <div className="shrink-0 text-right">
            {o.cargo && <Selo tom={/presidente|relator|coordenador/i.test(o.cargo) ? "destaque" : "neutro"}>{o.cargo}</Selo>}
            <div className="suave mt-0.5 text-xs tabular-nums">
              {data(o.inicio)} – {o.fim ? data(o.fim) : "atual"}
            </div>
          </div>
        </li>
      ))}
    </ul>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
