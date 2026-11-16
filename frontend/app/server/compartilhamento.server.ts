/*
 * Dados das imagens de prévia. As chamadas são compartilhadas (obterComCache): quem pede a imagem é o robô de
 * uma plataforma, não um visitante, e não deve gastar a cota de ninguém na API. Cada parâmetro é validado contra
 * um conjunto finito (ids existentes, legislaturas e anos da base), porque a chave do cache vem da URL.
 */
import { getWithCache } from "~/lib/api.server";
import {
  deputyPreview,
  supplierPreview,
  frontPreview,
  bodyPreview,
  partyPreview,
  proposalPreview,
  sectionPreview,
  votingPreview,
  type Preview,
} from "~/lib/compartilhamento";
import { isCpf } from "~/lib/formato";
import type { Profile } from "~/types/deputados";
import type { SupplierDetail } from "~/types/gastos";
import type { ParliamentaryFrontDetail } from "~/types/frentes";
import type { LegislativeBodyDetail } from "~/types/orgaos";
import type { PartyDetail } from "~/types/partidos";
import type { LegislativeProposalDetail } from "~/types/proposicoes";
import type { VotingEventDetail } from "~/types/votacoes";
import { validYear, validTerm } from "./referencias.server";

const TTL = 600;

export const PREVIEW_KINDS = ["deputados", "votacoes", "proposicoes", "partidos", "frentes", "orgaos", "fornecedores", "secao"] as const;
export type PreviewKind = (typeof PREVIEW_KINDS)[number];

/** Prévia e os parâmetros que a definem (para a chave do cache); null se o item não existe ou não tem prévia. */
export async function itemPreview(
  kind: string,
  id: string,
  search: URLSearchParams,
): Promise<{ previa: Preview; parametros: Record<string, string> } | null> {
  const integer = /^[1-9]\d{0,9}$/.test(id) ? Number(id) : null;
  try {
    switch (kind) {
      case "deputados": {
        const term = await validTerm(search.get("legislatura"));
        if (integer == null || term === false) return null;
        const p = await getWithCache<Profile>(`/api/deputados/${integer}`, TTL, { legislatura: term });
        return { previa: deputyPreview(p), parametros: { legislatura: String(p.legislatura) } };
      }
      case "partidos": {
        const term = await validTerm(search.get("legislatura"));
        if (integer == null || term === false) return null;
        const d = await getWithCache<PartyDetail>(`/api/partidos/${integer}`, TTL, { legislatura: term });
        return { previa: partyPreview(d), parametros: { legislatura: String(d.legislatura) } };
      }
      case "votacoes":
        if (!/^\d{1,12}-\d{1,4}$/.test(id)) return null;
        return { previa: votingPreview(await getWithCache<VotingEventDetail>(`/api/votacoes/${id}`, TTL)), parametros: {} };
      case "proposicoes":
        if (integer == null) return null;
        return { previa: proposalPreview(await getWithCache<LegislativeProposalDetail>(`/api/proposicoes/${integer}`, TTL)), parametros: {} };
      case "frentes":
        if (integer == null) return null;
        return { previa: frontPreview(await getWithCache<ParliamentaryFrontDetail>(`/api/frentes/${integer}`, TTL)), parametros: {} };
      case "orgaos": {
        const year = await validYear(search.get("ano"), "eventos");
        if (integer == null || year === false) return null;
        const o = await getWithCache<LegislativeBodyDetail>(`/api/orgaos/${integer}`, TTL, { ano: year });
        return { previa: bodyPreview(o), parametros: { ano: String(o.ano) } };
      }
      case "fornecedores": {
        const year = await validYear(search.get("ano"), "despesas");
        if (integer == null || year === false) return null;
        const f = await getWithCache<SupplierDetail>(`/api/fornecedores/${integer}`, TTL, { ano: year });
        // Pessoa física: sem prévia (decisão D-4 da especificação de circulação).
        if (isCpf(f.cnpjCpf)) return null;
        return { previa: supplierPreview(f), parametros: { ano: String(f.ano) } };
      }
      case "secao": {
        const preview = sectionPreview(id);
        return preview ? { previa: preview, parametros: {} } : null;
      }
      default:
        return null;
    }
  } catch {
    // 404, 202 (proposição pedida à Câmara) ou API fora: sem imagem.
    return null;
  }
}
