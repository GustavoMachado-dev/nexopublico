/*
 * Dados das imagens de prévia. As chamadas são compartilhadas (obterComCache): quem pede a imagem é o robô de
 * uma plataforma, não um visitante, e não deve gastar a cota de ninguém na API. Cada parâmetro é validado contra
 * um conjunto finito (ids existentes, legislaturas e anos da base), porque a chave do cache vem da URL.
 */
import { obterComCache } from "~/lib/api.server";
import {
  previaDeputado,
  previaFornecedor,
  previaFrente,
  previaOrgao,
  previaPartido,
  previaProposicao,
  previaSecao,
  previaVotacao,
  type Previa,
} from "~/lib/compartilhamento";
import { ehCpf } from "~/lib/formato";
import type { Perfil } from "~/types/deputados";
import type { FornecedorDetalhe } from "~/types/gastos";
import type { FrenteDetalhe } from "~/types/frentes";
import type { OrgaoDetalhe } from "~/types/orgaos";
import type { PartidoDetalhe } from "~/types/partidos";
import type { ProposicaoDetalhe } from "~/types/proposicoes";
import type { VotacaoDetalhe } from "~/types/votacoes";
import { anosDisponiveis, referencias } from "./referencias.server";

const TTL = 600;

export const TIPOS_PREVIA = ["deputados", "votacoes", "proposicoes", "partidos", "frentes", "orgaos", "fornecedores", "secao"] as const;
export type TipoPrevia = (typeof TIPOS_PREVIA)[number];

/** Prévia e os parâmetros que a definem (para a chave do cache); null se o item não existe ou não tem prévia. */
export async function previaDoItem(
  tipo: string,
  id: string,
  busca: URLSearchParams,
): Promise<{ previa: Previa; parametros: Record<string, string> } | null> {
  const inteiro = /^[1-9]\d{0,9}$/.test(id) ? Number(id) : null;
  try {
    switch (tipo) {
      case "deputados": {
        const legislatura = await legislaturaValida(busca.get("legislatura"));
        if (inteiro == null || legislatura === false) return null;
        const p = await obterComCache<Perfil>(`/api/deputados/${inteiro}`, TTL, { legislatura });
        return { previa: previaDeputado(p), parametros: { legislatura: String(p.legislatura) } };
      }
      case "partidos": {
        const legislatura = await legislaturaValida(busca.get("legislatura"));
        if (inteiro == null || legislatura === false) return null;
        const d = await obterComCache<PartidoDetalhe>(`/api/partidos/${inteiro}`, TTL, { legislatura });
        return { previa: previaPartido(d), parametros: { legislatura: String(d.legislatura) } };
      }
      case "votacoes":
        if (!/^\d{1,12}-\d{1,4}$/.test(id)) return null;
        return { previa: previaVotacao(await obterComCache<VotacaoDetalhe>(`/api/votacoes/${id}`, TTL)), parametros: {} };
      case "proposicoes":
        if (inteiro == null) return null;
        return { previa: previaProposicao(await obterComCache<ProposicaoDetalhe>(`/api/proposicoes/${inteiro}`, TTL)), parametros: {} };
      case "frentes":
        if (inteiro == null) return null;
        return { previa: previaFrente(await obterComCache<FrenteDetalhe>(`/api/frentes/${inteiro}`, TTL)), parametros: {} };
      case "orgaos": {
        const ano = await anoValido(busca.get("ano"), "eventos");
        if (inteiro == null || ano === false) return null;
        const o = await obterComCache<OrgaoDetalhe>(`/api/orgaos/${inteiro}`, TTL, { ano });
        return { previa: previaOrgao(o), parametros: { ano: String(o.ano) } };
      }
      case "fornecedores": {
        const ano = await anoValido(busca.get("ano"), "despesas");
        if (inteiro == null || ano === false) return null;
        const f = await obterComCache<FornecedorDetalhe>(`/api/fornecedores/${inteiro}`, TTL, { ano });
        // Pessoa física: sem prévia (decisão D-4 da especificação de circulação).
        if (ehCpf(f.cnpjCpf)) return null;
        return { previa: previaFornecedor(f), parametros: { ano: String(f.ano) } };
      }
      case "secao": {
        const previa = previaSecao(id);
        return previa ? { previa, parametros: {} } : null;
      }
      default:
        return null;
    }
  } catch {
    // 404, 202 (proposição pedida à Câmara) ou API fora: sem imagem.
    return null;
  }
}

/** Legislatura da URL, se existe na base; undefined sem parâmetro; false se inválida. */
async function legislaturaValida(valor: string | null): Promise<number | undefined | false> {
  if (valor == null || valor === "") return undefined;
  const n = Number(valor);
  const { legislaturas } = await referencias();
  return legislaturas.some((l) => l.id === n) ? n : false;
}

/** Ano da URL, se há dados dele na base; undefined sem parâmetro; false se inválido. */
async function anoValido(valor: string | null, recurso: string): Promise<number | undefined | false> {
  if (valor == null || valor === "") return undefined;
  const n = Number(valor);
  return (await anosDisponiveis(recurso)).includes(n) ? n : false;
}
