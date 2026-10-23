import { useState } from "react";
import type { Route } from "./+types/partido";
import { LinkDeputado } from "~/components/deputado";
import { LinhaSerie } from "~/components/graficos";
import { CartaoMetrica, Secao, Selo, TituloPagina, ValorIndicador, baseIndicador } from "~/components/ui";
import { buscarPartido } from "~/server/partidos.server";
import { comCache } from "~/lib/cache-cliente";
import { data, indice, mesAno, moedaCompacta, numero } from "~/lib/formato";
import type { Migracao } from "~/types/partidos";
import { idDaRota } from "~/lib/url";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaPartido } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { LinkRelatorio } from "~/components/relatorio";
import { anosDaLegislatura, FONTES } from "~/lib/citacao";
import { useReferencias } from "~/lib/use-referencias";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  return { detalhe: await buscarPartido(request, id, legislatura) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("partido", args);

export default function PartidoPagina({ loaderData }: Route.ComponentProps) {
  const { detalhe: d } = loaderData;
  const { legislaturas } = useReferencias();
  const p = d.partido;
  const [mostrarTodos, setMostrarTodos] = useState(false);
  const emExercicio = d.membros.filter((m) => m.situacao === "Exercício");
  const outros = d.membros.filter((m) => m.situacao !== "Exercício");
  const periodo = `${d.legislatura}ª legislatura`;
  const previa = previaPartido(d);

  return (
    <>
      <MetaPagina
        titulo={`${p.sigla} — ${p.nome}`}
        descricao={descricaoPrevia(previa)}
        imagem={imagemPrevia("partidos", p.id, previa, { legislatura: d.legislatura })}
      />
      <TituloPagina
        sobretitulo={`Partido${d.numeroEleitoral ? ` · número ${d.numeroEleitoral}` : ""} · ${periodo}`}
        titulo={`${p.sigla} — ${p.nome}`}
        voltar={{ href: "/partidos", texto: "Partidos" }}
        acoes={<LinkRelatorio recortes={[`partido:${p.id}`]} />}
      />

      <div className="space-y-6">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <CartaoMetrica rotulo="Bancada" valor={numero(p.bancada)} detalhe="deputados em exercício" />
          <CartaoMetrica rotulo="Coesão média" valor={indice(p.coesaoMedia)} detalhe="0 = dividida, 1 = unânime" metrica="coesao" periodo={periodo} />
          <CartaoMetrica
            rotulo="Alinhamento com o governo"
            valor={<ValorIndicador indicador={p.alinhamentoGoverno} />}
            detalhe={baseIndicador(p.alinhamentoGoverno) && `${baseIndicador(p.alinhamentoGoverno)} orientações`}
            metrica="alinhamentoGoverno"
            periodo={periodo}
          />
          <CartaoMetrica
            rotulo="Gasto médio por deputado"
            valor={moedaCompacta(p.gastoMedioPorDeputado)}
            detalhe={`total do partido: ${moedaCompacta(p.gastoTotal)}`}
            metrica="gasto"
            periodo={periodo}
          />
        </div>

        {d.bancadaNoTempo.length > 1 && (
          <Secao titulo="Bancada ao longo do tempo" descricao="Deputados em exercício no primeiro dia de cada mês.">
            <LinhaSerie
              pontos={d.bancadaNoTempo.map((b) => ({ x: b.mes, y: b.deputados }))}
              formatar={(v) => numero(Math.round(v))}
              rotuloX={mesAno}
            />
          </Secao>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          <ListaMigracoes titulo="Entradas" descricao="Deputados que vieram de outro partido." itens={d.entradas} prefixo="veio do" />
          <ListaMigracoes titulo="Saídas" descricao="Deputados que foram para outro partido." itens={d.saidas} prefixo="foi para o" />
        </div>

        <Secao titulo={`Membros (${numero(d.membros.length)})`} descricao="Deputados com mandato pelo partido na legislatura.">
          <ul className="grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {emExercicio.map((m) => (
              <li key={m.deputado.id}>
                <LinkDeputado deputado={m.deputado} mostrarPartido={false} />
                <span className="suave ml-1 text-xs">{m.deputado.uf}</span>
              </li>
            ))}
          </ul>
          {outros.length > 0 && (
            <div className="mt-4 border-t border-slate-100 pt-3 dark:border-slate-800">
              <button type="button" className="link text-sm" aria-expanded={mostrarTodos} onClick={() => setMostrarTodos((m) => !m)}>
                {mostrarTodos ? "Esconder" : "Mostrar"} {numero(outros.length)} fora de exercício (licenciados, suplentes que saíram, ex-membros)
              </button>
              {mostrarTodos && (
                <ul className="mt-3 grid gap-x-6 gap-y-1.5 text-sm sm:grid-cols-2 lg:grid-cols-3">
                  {outros.map((m) => (
                    <li key={m.deputado.id} className="flex items-center gap-2">
                      <LinkDeputado deputado={m.deputado} mostrarPartido={false} />
                      {m.situacao && <Selo>{m.situacao}</Selo>}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </Secao>
      </div>
      <ComoCitar titulo={`${p.sigla} — ${p.nome} na ${periodo}`} recursos={[...FONTES.partidos, ...FONTES.deputados, ...FONTES.votacoes]} anos={anosDaLegislatura(legislaturas, d.legislatura)} efetivos={{ legislatura: d.legislatura }} />
    </>
  );
}

function ListaMigracoes({ titulo, descricao, itens, prefixo }: { titulo: string; descricao: string; itens: Migracao[]; prefixo: string }) {
  return (
    <Secao titulo={`${titulo} (${numero(itens.length)})`} descricao={descricao}>
      {itens.length === 0 ? (
        <p className="suave text-sm">Nenhuma nesta legislatura.</p>
      ) : (
        <ul className="space-y-1.5 text-sm">
          {itens.map((m, i) => (
            <li key={`${m.deputado.id}-${i}`} className="flex flex-wrap items-center justify-between gap-2">
              <span>
                <LinkDeputado deputado={m.deputado} mostrarPartido={false} />
                <span className="suave ml-1 text-xs">
                  {prefixo} {m.outroPartido ?? "sem partido"}
                </span>
              </span>
              <span className="suave text-xs tabular-nums">{data(m.data)}</span>
            </li>
          ))}
        </ul>
      )}
    </Secao>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
