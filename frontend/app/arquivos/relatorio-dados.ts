import type { Route } from "./+types/relatorio-dados";
import { obter, obterOuAguardar } from "~/lib/api.server";
import { FONTES, selecionarCargas } from "~/lib/citacao";
import type { Recorte } from "~/lib/relatorio/contexto";
import { lerChave } from "~/lib/relatorio/recortes";
import { anoMaisRecente, situacaoDados } from "~/server/referencias.server";
import type { ComparacaoDeputados, GastosDeputado, Perfil } from "~/types/deputados";
import type { PanoramaGastos } from "~/types/gastos";
import type { PartidoDetalhe } from "~/types/partidos";
import type { ProposicaoDetalhe } from "~/types/proposicoes";
import type { VotacaoDetalhe } from "~/types/votacoes";

/*
 * Dados de um recorte para os relatórios com IA (/relatorios/dados?chave=deputado:220593): a resposta da API
 * pública, sem endereços de fotos e documentos (só gastariam tokens) e sem lançamentos individuais da cota (que
 * trazem o documento de fornecedores pessoas físicas), com a fonte, a data da carga e o SHA-256 dos arquivos.
 * Os dados são os mesmos que qualquer visitante vê; a chamada conta no limite de requisições do visitante.
 */

export async function loader({ request }: Route.LoaderArgs) {
  const chave = new URL(request.url).searchParams.get("chave") ?? "";
  const c = lerChave(chave);
  if (!c) return erro(400, "Recorte inválido.");
  try {
    const situacao = await situacaoDados().catch(() => null);
    const origem = (recursos: readonly string[], anos?: number[]) => {
      const cargas = selecionarCargas(situacao?.cargas ?? [], recursos, anos);
      const datas = cargas.map((x) => x.concluidaEm).filter((x): x is string => !!x).sort();
      return {
        carga: datas.length ? datas[datas.length - 1].slice(0, 10) : null,
        arquivos: cargas.map((x) => ({ recurso: x.recurso, ano: x.ano, sha256: x.sha256 ?? null })),
      };
    };
    let r: Omit<Recorte, "chave">;
    switch (c.tipo) {
      case "deputado": {
        const p = await obter<Perfil>(request, `/api/deputados/${c.alvo}`);
        const ano = await anoMaisRecente("votacoes");
        r = { rotulo: `${p.nome}: perfil e métricas`, fonte: `/api/deputados/${c.alvo}`, ...origem([...FONTES.deputados, ...FONTES.votacoes, ...FONTES.proposicoes], [ano]), dados: limpar(p) };
        break;
      }
      case "gastos-deputado": {
        const ano = c.ano ?? (await anoMaisRecente("despesas"));
        const g = await obter<GastosDeputado>(request, `/api/deputados/${c.alvo}/gastos`, { ano, itens: 1 });
        const { lancamentos: _, ...semLancamentos } = g;
        r = { rotulo: `${g.deputado.nome}: gastos da cota em ${ano}`, fonte: `/api/deputados/${c.alvo}/gastos?ano=${ano}`, ...origem(FONTES.despesas, [ano]), dados: limpar(semLancamentos) };
        break;
      }
      case "comparacao": {
        const ano = c.ano ?? (await anoMaisRecente("despesas"));
        const comp = await obter<ComparacaoDeputados>(request, "/api/deputados/comparar", { ids: c.alvo.split(","), ano });
        r = { rotulo: `Comparação de ${c.alvo.split(",").length} deputados (${ano})`, fonte: `/api/deputados/comparar?ids=${c.alvo}&ano=${ano}`, ...origem([...FONTES.deputados, ...FONTES.votacoes, ...FONTES.despesas], [ano]), dados: limpar(comp) };
        break;
      }
      case "votacao": {
        const v = await obter<VotacaoDetalhe>(request, `/api/votacoes/${encodeURIComponent(c.alvo)}`);
        r = { rotulo: `Votação ${c.alvo}`, fonte: `/api/votacoes/${c.alvo}`, ...origem(FONTES.votacoes, [Number(String(v.data).slice(0, 4))]), dados: limpar(v) };
        break;
      }
      case "proposicao": {
        const p = await obterOuAguardar<ProposicaoDetalhe>(request, `/api/proposicoes/${c.alvo}`);
        if (p.carregando) return erro(409, "Esta proposição ainda está sendo buscada na Câmara. Tente de novo em alguns segundos.");
        r = { rotulo: p.dados.titulo, fonte: `/api/proposicoes/${c.alvo}`, ...origem(FONTES.proposicoes), dados: limpar(p.dados) };
        break;
      }
      case "partido": {
        const p = await obter<PartidoDetalhe>(request, `/api/partidos/${c.alvo}`);
        r = { rotulo: `Partido ${p.partido.sigla}`, fonte: `/api/partidos/${c.alvo}`, ...origem([...FONTES.partidos, ...FONTES.votacoes]), dados: limpar(p) };
        break;
      }
      case "gastos": {
        const ano = c.ano ?? (await anoMaisRecente("despesas"));
        const g = await obter<PanoramaGastos>(request, "/api/gastos", { ano });
        r = { rotulo: `Panorama dos gastos da cota em ${ano}`, fonte: `/api/gastos?ano=${ano}`, ...origem(FONTES.despesas, [ano]), dados: limpar(g) };
        break;
      }
    }
    return Response.json({ chave, ...r } satisfies Recorte, { headers: { "Cache-Control": "no-store" } });
  } catch (e) {
    const status = (e as { init?: { status?: number } | null }).init?.status;
    if (status === 404) return erro(404, "Não encontrado na base.");
    if (status === 429) return erro(429, "Muitas consultas seguidas. Aguarde um minuto.");
    return erro(502, "Não foi possível obter os dados agora. Tente de novo.");
  }
}

/** Sem campos de endereço (fotos, documentos, sites): não informam o relatório e gastam tokens. */
function limpar(v: unknown): unknown {
  if (Array.isArray(v)) return v.map(limpar);
  if (v && typeof v === "object") {
    return Object.fromEntries(Object.entries(v).filter(([k]) => !/^(url|uri)/i.test(k)).map(([k, x]) => [k, limpar(x)]));
  }
  return v;
}

function erro(status: number, mensagem: string) {
  return Response.json({ erro: mensagem }, { status, headers: { "Cache-Control": "no-store" } });
}
