/**
 * Data for the preview images. The calls are shared (backend.getShared): whoever requests the image is a platform's
 * bot, not a visitor, and must not spend anyone's API quota. Each parameter is validated against a finite set
 * (existing ids, legislative terms and years in the database), because the cache key comes from the URL.
 *
 * @module ~/server/sharing.server
 * @layer application
 */
import { backend } from "~/infra/container.server";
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
} from "~/lib/sharing";
import { isCpf } from "~/lib/format";
import type { Profile } from "~/types/deputies";
import type { SupplierDetail } from "~/types/spending";
import type { ParliamentaryFrontDetail } from "~/types/fronts";
import type { LegislativeBodyDetail } from "~/types/bodies";
import type { PartyDetail } from "~/types/parties";
import type { LegislativeProposalDetail } from "~/types/proposals";
import type { VotingEventDetail } from "~/types/voting";
import { validYear, validTerm } from "./references.server";

const TTL = 600;

/** Kinds of page that have a preview image, as they appear in /imagens/:tipo/:id.png. */
export const PREVIEW_KINDS = ["deputados", "votacoes", "proposicoes", "partidos", "frentes", "orgaos", "fornecedores", "secao"] as const;
/** One kind of page with a preview image. */
export type PreviewKind = (typeof PREVIEW_KINDS)[number];

/**
 * Preview and the parameters that define it (for the cache key); null if the item does not exist or has no preview.
 *
 * @endpoint GET /api/deputados/{integer}
 * @endpoint GET /api/partidos/{integer}
 * @endpoint GET /api/votacoes/{id}
 * @endpoint GET /api/proposicoes/{integer}
 * @endpoint GET /api/frentes/{integer}
 * @endpoint GET /api/orgaos/{integer}
 * @endpoint GET /api/fornecedores/{integer}
 */
export async function itemPreview(
  kind: string,
  id: string,
  search: URLSearchParams,
): Promise<{ preview: Preview; parameters: Record<string, string> } | null> {
  const integer = /^[1-9]\d{0,9}$/.test(id) ? Number(id) : null;
  try {
    switch (kind) {
      case "deputados": {
        const term = await validTerm(search.get("legislatura"));
        if (integer == null || term === false) return null;
        const p = await backend.getShared<Profile>(`/api/deputados/${integer}`, TTL, { legislatura: term });
        return { preview: deputyPreview(p), parameters: { legislatura: String(p.legislatura) } };
      }
      case "partidos": {
        const term = await validTerm(search.get("legislatura"));
        if (integer == null || term === false) return null;
        const d = await backend.getShared<PartyDetail>(`/api/partidos/${integer}`, TTL, { legislatura: term });
        return { preview: partyPreview(d), parameters: { legislatura: String(d.legislatura) } };
      }
      case "votacoes":
        if (!/^\d{1,12}-\d{1,4}$/.test(id)) return null;
        return { preview: votingPreview(await backend.getShared<VotingEventDetail>(`/api/votacoes/${id}`, TTL)), parameters: {} };
      case "proposicoes":
        if (integer == null) return null;
        return { preview: proposalPreview(await backend.getShared<LegislativeProposalDetail>(`/api/proposicoes/${integer}`, TTL)), parameters: {} };
      case "frentes":
        if (integer == null) return null;
        return { preview: frontPreview(await backend.getShared<ParliamentaryFrontDetail>(`/api/frentes/${integer}`, TTL)), parameters: {} };
      case "orgaos": {
        const year = await validYear(search.get("ano"), "eventos");
        if (integer == null || year === false) return null;
        const o = await backend.getShared<LegislativeBodyDetail>(`/api/orgaos/${integer}`, TTL, { ano: year });
        return { preview: bodyPreview(o), parameters: { ano: String(o.ano) } };
      }
      case "fornecedores": {
        const year = await validYear(search.get("ano"), "despesas");
        if (integer == null || year === false) return null;
        const f = await backend.getShared<SupplierDetail>(`/api/fornecedores/${integer}`, TTL, { ano: year });
        // Individual (natural person): no preview (decision D-4 of the circulation spec).
        if (isCpf(f.cnpjCpf)) return null;
        return { preview: supplierPreview(f), parameters: { ano: String(f.ano) } };
      }
      case "secao": {
        const preview = sectionPreview(id);
        return preview ? { preview, parameters: {} } : null;
      }
      default:
        return null;
    }
  } catch {
    // 404, 202 (proposal requested from the Chamber) or API down: no image.
    return null;
  }
}
