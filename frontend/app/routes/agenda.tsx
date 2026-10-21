import { Link } from "react-router";
import type { Route } from "./+types/agenda";
import { Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, type DefinicaoFiltro } from "~/components/filtros";
import { IconeDocumento, IconeExterno } from "~/components/icones";
import { Paginacao } from "~/components/tabela";
import { Ressalva, Secao, Selo, TextoRecolhivel, TituloPagina } from "~/components/ui";
import { listarEventos } from "~/server/orgaos.server";
import { comCache } from "~/lib/cache-cliente";
import { diaDaSemana, hojeEmBrasilia, inicioDaSemana, somarDias, valida } from "~/lib/datas";
import { data } from "~/lib/formato";
import type { Evento } from "~/types/orgaos";
import { useLinkComParametros } from "~/lib/use-parametros";
import { useReferencias } from "~/lib/use-referencias";
import { linkExterno } from "~/lib/url";
import { MetaPagina } from "~/components/compartilhamento";
import { situacaoDados } from "~/server/referencias.server";

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const hoje = hojeEmBrasilia();
  const pedida = busca.get("semana");
  // Sem semana escolhida: a corrente, ou, se a base não tem eventos de hoje em diante, a do último evento.
  const ultimoEvento = (await situacaoDados().catch(() => null))?.datas.ultimoEvento ?? null;
  const referencia = ultimoEvento && ultimoEvento < hoje ? ultimoEvento : hoje;
  const inicio = inicioDaSemana(valida(pedida) ? pedida : referencia);
  const fim = somarDias(inicio, 6);
  const eventos = await listarEventos(request, {
    dataInicio: inicio,
    dataFim: fim,
    orgao: busca.get("orgao"),
    tipo: busca.get("tipo"),
    pagina: busca.get("pagina"),
    itens: 50,
  });
  return { eventos, inicio, fim, hoje, semanaDoUltimoEvento: !valida(pedida) && referencia !== hoje ? ultimoEvento : null };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("agenda", args);

export default function Agenda({ loaderData }: Route.ComponentProps) {
  const { eventos, inicio, fim, hoje, semanaDoUltimoEvento } = loaderData;
  const refs = useReferencias();
  const linkCom = useLinkComParametros();
  const semanaAtual = inicioDaSemana(hoje);

  const porDia = new Map<string, Evento[]>();
  for (const e of eventos.itens) {
    const dia = e.inicio?.slice(0, 10) ?? "sem data";
    porDia.set(dia, [...(porDia.get(dia) ?? []), e]);
  }

  const opcoesOrgao = [
    { valor: "PLEN", texto: "PLEN — Plenário" },
    ...refs.comissoes.map((c) => ({ valor: c.sigla ?? c.id, texto: `${c.sigla} — ${c.nome}` })),
  ];
  const opcoesTipo = refs.tiposEvento.map((t) => ({ valor: t.nome, texto: t.nome }));
  const filtros: DefinicaoFiltro[] = [
    { param: "orgao", rotulo: "Órgão" },
    { param: "tipo", rotulo: "Tipo" },
  ];

  return (
    <>
      <MetaPagina titulo="Agenda da Câmara" />
      <TituloPagina
        titulo="Agenda"
        descricao="Sessões, reuniões de comissão e audiências públicas, semana a semana."
        acoes={
          <Link to="/orgaos" className="botao">
            Comissões e órgãos
          </Link>
        }
      />

      {semanaDoUltimoEvento && (
        <Ressalva className="mb-4">
          A base não tem eventos de hoje em diante. Mostrando a semana do último evento carregado ({data(semanaDoUltimoEvento)}); use as
          setas para navegar.
        </Ressalva>
      )}
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <Link to={linkCom({ semana: somarDias(inicio, -7) })} className="botao" preventScrollReset>
          ← Semana anterior
        </Link>
        <span className="px-2 font-medium tabular-nums">
          {data(inicio)} a {data(fim)}
        </span>
        <Link to={linkCom({ semana: somarDias(inicio, 7) })} className="botao" preventScrollReset>
          Próxima semana →
        </Link>
        {inicio !== semanaAtual && (
          <Link to={linkCom({ semana: null })} className="link text-sm" preventScrollReset>
            Voltar para esta semana
          </Link>
        )}
      </div>

      <BarraFiltros filtros={filtros} manter={["semana"]}>
        <CampoSelecao nome="orgao" rotulo="Órgão" opcoes={opcoesOrgao} className="sm:col-span-2" />
        <CampoSelecao nome="tipo" rotulo="Tipo de evento" opcoes={opcoesTipo} className="sm:col-span-2" />
      </BarraFiltros>

      {eventos.itens.length === 0 ? (
        <Secao>
          <Vazio
            titulo="Nenhum evento nesta semana"
            sugestao="A Câmara publica a agenda com poucos dias de antecedência, e o recesso não tem sessões. Veja a semana anterior."
          />
        </Secao>
      ) : (
        <div className="space-y-6">
          {[...porDia.entries()].map(([dia, lista]) => (
            <section key={dia} aria-labelledby={`dia-${dia}`}>
              <h2 id={`dia-${dia}`} className="mb-2 flex items-baseline gap-2 font-semibold">
                <span className="capitalize">{dia === "sem data" ? dia : diaDaSemana(dia)}</span>
                <span className="suave text-sm font-normal tabular-nums">{dia !== "sem data" && data(dia)}</span>
                {dia === hoje && <Selo tom="destaque">hoje</Selo>}
              </h2>
              <ul className="space-y-2">
                {lista.map((e) => (
                  <li key={e.id} className="cartao grid gap-3 p-4 sm:grid-cols-[6rem_1fr]">
                    <div className="text-sm font-semibold tabular-nums">
                      {e.inicio?.slice(11, 16) ?? "—"}
                      {e.fim && <span className="suave font-normal"> – {e.fim.slice(11, 16)}</span>}
                    </div>
                    <div className="min-w-0">
                      <div className="flex flex-wrap items-center gap-2 text-sm">
                        <span className="font-medium">{e.tipo ?? "Evento"}</span>
                        {e.orgaos.map((o) => (
                          <Selo key={o} tom="destaque">
                            {o}
                          </Selo>
                        ))}
                        {e.situacao && <Selo tom={/cancelad/i.test(e.situacao) ? "aviso" : "neutro"}>{e.situacao}</Selo>}
                      </div>
                      {e.descricao && (
                        <div className="mt-1.5">
                          <TextoRecolhivel texto={e.descricao.replace(/\r/g, "")} linhas={2} />
                        </div>
                      )}
                      <div className="suave mt-1.5 flex flex-wrap gap-x-4 gap-y-1 text-xs">
                        {e.local && <span>{e.local}</span>}
                        {linkExterno(e.urlPauta) && (
                          <a href={linkExterno(e.urlPauta)} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1">
                            <IconeDocumento className="size-3.5" /> Pauta <IconeExterno className="size-3" />
                          </a>
                        )}
                      </div>
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          ))}
          <Paginacao pagina={eventos} />
        </div>
      )}
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
