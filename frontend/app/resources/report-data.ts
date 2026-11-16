import type { Route } from "./+types/report-data";
import { get, getOrAwait } from "~/lib/api.server";
import { SOURCES, selectLoads } from "~/lib/citation";
import type { DataSlice } from "~/lib/report/context";
import { readKey } from "~/lib/report/slices";
import { latestYear, dataStatus } from "~/server/references.server";
import type { DeputyComparison, DeputySpendingView, Profile } from "~/types/deputies";
import type { SpendingOverview } from "~/types/spending";
import type { PartyDetail } from "~/types/parties";
import type { LegislativeProposalDetail } from "~/types/proposals";
import type { VotingEventDetail } from "~/types/voting";

/*
 * Data for one slice, for the AI reports (/relatorios/dados?chave=deputado:220593): the public API response, without
 * photo and document URLs (they would only waste tokens) and without individual allowance expense entries (which
 * carry the tax ID of suppliers who are individuals), with the source, the data load date and the files' SHA-256.
 * The data is the same any visitor sees; the call counts toward the visitor's request limit.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const key = new URL(request.url).searchParams.get("chave") ?? "";
  const c = readKey(key);
  if (!c) return error(400, "Recorte inválido.");
  try {
    const situation = await dataStatus().catch(() => null);
    const origin = (resources: readonly string[], years?: number[]) => {
      const loads = selectLoads(situation?.cargas ?? [], resources, years);
      const dates = loads.map((x) => x.concluidaEm).filter((x): x is string => !!x).sort();
      return {
        carga: dates.length ? dates[dates.length - 1].slice(0, 10) : null,
        arquivos: loads.map((x) => ({ recurso: x.recurso, ano: x.ano, sha256: x.sha256 ?? null })),
      };
    };
    let r: Omit<DataSlice, "chave">;
    switch (c.kind) {
      case "deputado": {
        const p = await get<Profile>(request, `/api/deputados/${c.target}`);
        const year = await latestYear("votacoes");
        r = { rotulo: `${p.nome}: perfil e métricas`, fonte: `/api/deputados/${c.target}`, ...origin([...SOURCES.deputados, ...SOURCES.votacoes, ...SOURCES.proposicoes], [year]), dados: clear(p) };
        break;
      }
      case "gastos-deputado": {
        const year = c.year ?? (await latestYear("despesas"));
        const g = await get<DeputySpendingView>(request, `/api/deputados/${c.target}/gastos`, { ano: year, itens: 1 });
        const { lancamentos: _, ...withoutEntries } = g;
        r = { rotulo: `${g.deputado.nome}: gastos da cota em ${year}`, fonte: `/api/deputados/${c.target}/gastos?ano=${year}`, ...origin(SOURCES.despesas, [year]), dados: clear(withoutEntries) };
        break;
      }
      case "comparacao": {
        const year = c.year ?? (await latestYear("despesas"));
        const comp = await get<DeputyComparison>(request, "/api/deputados/comparar", { ids: c.target.split(","), ano: year });
        r = { rotulo: `Comparação de ${c.target.split(",").length} deputados (${year})`, fonte: `/api/deputados/comparar?ids=${c.target}&ano=${year}`, ...origin([...SOURCES.deputados, ...SOURCES.votacoes, ...SOURCES.despesas], [year]), dados: clear(comp) };
        break;
      }
      case "votacao": {
        const v = await get<VotingEventDetail>(request, `/api/votacoes/${encodeURIComponent(c.target)}`);
        r = { rotulo: `Votação ${c.target}`, fonte: `/api/votacoes/${c.target}`, ...origin(SOURCES.votacoes, [Number(String(v.data).slice(0, 4))]), dados: clear(v) };
        break;
      }
      case "proposicao": {
        const p = await getOrAwait<LegislativeProposalDetail>(request, `/api/proposicoes/${c.target}`);
        if (p.carregando) return error(409, "Esta proposição ainda está sendo buscada na Câmara. Tente de novo em alguns segundos.");
        r = { rotulo: p.dados.titulo, fonte: `/api/proposicoes/${c.target}`, ...origin(SOURCES.proposicoes), dados: clear(p.dados) };
        break;
      }
      case "partido": {
        const p = await get<PartyDetail>(request, `/api/partidos/${c.target}`);
        r = { rotulo: `Partido ${p.partido.sigla}`, fonte: `/api/partidos/${c.target}`, ...origin([...SOURCES.partidos, ...SOURCES.votacoes]), dados: clear(p) };
        break;
      }
      case "gastos": {
        const year = c.year ?? (await latestYear("despesas"));
        const g = await get<SpendingOverview>(request, "/api/gastos", { ano: year });
        r = { rotulo: `Panorama dos gastos da cota em ${year}`, fonte: `/api/gastos?ano=${year}`, ...origin(SOURCES.despesas, [year]), dados: clear(g) };
        break;
      }
    }
    return Response.json({ chave: key, ...r } satisfies DataSlice, { headers: { "Cache-Control": "no-store" } });
  } catch (e) {
    const status = (e as { init?: { status?: number } | null }).init?.status;
    if (status === 404) return error(404, "Não encontrado na base.");
    if (status === 429) return error(429, "Muitas consultas seguidas. Aguarde um minuto.");
    return error(502, "Não foi possível obter os dados agora. Tente de novo.");
  }
}

/** Drops URL fields (photos, documents, websites): they add nothing to the report and waste tokens. */
function clear(v: unknown): unknown {
  if (Array.isArray(v)) return v.map(clear);
  if (v && typeof v === "object") {
    return Object.fromEntries(Object.entries(v).filter(([k]) => !/^(url|uri)/i.test(k)).map(([k, x]) => [k, clear(x)]));
  }
  return v;
}

function error(status: number, message: string) {
  return Response.json({ erro: message }, { status, headers: { "Cache-Control": "no-store" } });
}
