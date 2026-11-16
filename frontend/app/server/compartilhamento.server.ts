/*
 * Data for the preview images. The calls are shared (getWithCache): whoever requests the image is a platform's
 * bot, not a visitor, and must not spend anyone's API quota. Each parameter is validated against a finite set
 * (existing ids, legislative terms and years in the database), because the cache key comes from the URL.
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

/** Preview and the parameters that define it (for the cache key); null if the item does not exist or has no preview. */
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
        // Individual (natural person): no preview (decision D-4 of the circulation spec).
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
    // 404, 202 (proposal requested from the Chamber) or API down: no image.
    return null;
  }
}
