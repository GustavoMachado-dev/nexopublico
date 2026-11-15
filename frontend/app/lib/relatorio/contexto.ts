import { custo, dolares, MODELOS, type Esforco, type Uso } from "./modelos";
import { doProvedor, provedor, type IdProvedor } from "./provedores";

/*
 * Montagem do que vai ao modelo e da identificação do texto gerado (docs/spec-contas-ia-infra.md, 6.4 e 6.7).
 * Funções puras: a página só junta as peças.
 */

/** Arquivo da Câmara de onde vêm os dados de um recorte (como em "Como citar"). */
export type ArquivoOrigem = { recurso: string; ano: number | null; sha256: string | null };

/**
 * Um conjunto de dados escolhido para o relatório, como /relatorios/dados o devolve.
 *
 * @param fonte Endereço na API pública (com a consulta), citado pelo modelo e no apêndice.
 * @param carga Data da carga mais recente dos arquivos usados (AAAA-MM-DD).
 */
export type Recorte = { chave: string; rotulo: string; fonte: string; carga: string | null; arquivos: ArquivoOrigem[]; dados: unknown };

const atributo = (v: string) => v.replace(/&/g, "&amp;").replace(/"/g, "&quot;").replace(/</g, "&lt;");

/** Um bloco <dados> por recorte, com JSON compacto e os atributos de origem. */
export function montarDados(recortes: readonly Recorte[]): string {
  return recortes
    .map((r) => {
      const hashes = r.arquivos.map((a) => a.sha256).filter(Boolean).join(",");
      const attrs = [`fonte="${atributo(r.fonte)}"`, r.carga && `carga="${atributo(r.carga)}"`, hashes && `sha256="${atributo(hashes)}"`]
        .filter(Boolean)
        .join(" ");
      return `<dados ${attrs}>\n${JSON.stringify(r.dados)}\n</dados>`;
    })
    .join("\n\n");
}

/** Estimativa grosseira (antes de ter a chave para contar): cerca de 3 caracteres por token em JSON. */
export const tokensAproximados = (texto: string) => Math.ceil(texto.length / 3);

/**
 * Conjunto pronto para colar num chat de IA (ChatGPT, Claude, Gemini ou outro): as instruções do NexoPúblico ao
 * modelo, os dados escolhidos e o pedido, num texto só. É o mesmo conteúdo da geração feita aqui (sistema + dados +
 * pedido), reunido para quem prefere usar a própria interface da IA, sem chave de API. `sistema` é SISTEMA_RELATORIO.
 */
export function pacoteIa(sistema: string, recortes: readonly Recorte[], pedido: string): string {
  const p = pedido.trim();
  return [
    sistema.trim(),
    "",
    "---",
    "",
    montarDados(recortes),
    "",
    "---",
    "",
    `Pedido:\n${p || "(descreva aqui o relatório que você quer a partir dos dados acima)"}`,
  ].join("\n");
}

/** provedor ausente: Claude (relatórios anteriores aos outros provedores). esforco só existe no Claude. */
export type Identificacao = { modelo: string; esforco: Esforco | null; data: string; provedor?: IdProvedor };

/** Cabeçalho obrigatório de todo relatório exibido, copiado, baixado ou salvo. */
export function cabecalho(i: Identificacao): string {
  return (
    `> Texto gerado por modelo de linguagem (\`${i.modelo}\`${i.provedor && i.provedor !== "anthropic" ? `, via ${provedor(i.provedor).empresa}` : ""}` +
    `${i.esforco ? `, esforço \`${i.esforco}\`` : ""}) em ${dataBr(i.data)}, a pedido do usuário, ` +
    "a partir dos dados listados no fim. Não foi revisado pelo NexoPúblico e pode conter erros; confira os números nas fontes."
  );
}

export type Apendice = {
  pedido: string;
  versaoSistema: string;
  recortes: readonly Pick<Recorte, "fonte" | "carga" | "arquivos">[];
  uso?: Uso | null;
  modeloId: string;
  site: string;
  provedor?: IdProvedor;
};

/** Apêndice: o pedido, a versão do prompt de sistema, os dados enviados e o uso de tokens. */
export function apendice(a: Apendice): string {
  const linhas = [
    "---",
    "",
    "## Sobre este relatório",
    "",
    `**Pedido:** ${a.pedido.replace(/\s+/g, " ").trim()}`,
    "",
    `**Instruções do NexoPúblico ao modelo:** versão ${a.versaoSistema}.`,
    "",
    "**Dados enviados:**",
    "",
    ...a.recortes.map((r) => {
      const hashes = r.arquivos.filter((x) => x.sha256).map((x) => `${x.recurso}${x.ano ? ` ${x.ano}` : ""}: \`${x.sha256}\``);
      return `- ${a.site}${r.fonte}${r.carga ? ` (carga de ${dataBr(r.carga)})` : ""}${hashes.length ? `; SHA-256 ${hashes.join("; ")}` : ""}`;
    }),
  ];
  if (a.uso && (a.uso.input_tokens || a.uso.output_tokens)) {
    const u = a.uso;
    linhas.push(
      "",
      `**Uso:** ${u.input_tokens.toLocaleString("pt-BR")} tokens de entrada, ${(u.cache_read_input_tokens ?? 0).toLocaleString("pt-BR")} lidos do cache, ` +
        `${(u.cache_creation_input_tokens ?? 0).toLocaleString("pt-BR")} gravados no cache e ${u.output_tokens.toLocaleString("pt-BR")} de saída; ` +
        custoTexto(a),
    );
  }
  return linhas.join("\n");
}

/** Custo pela tabela, quando o modelo é um dos Claude com preço conhecido; senão, quem cobra. */
function custoTexto(a: Apendice): string {
  const pv = provedor(a.provedor ?? "anthropic");
  const m = pv.id === "anthropic" ? MODELOS.find((x) => x.id === a.modeloId) : undefined;
  return m && a.uso
    ? `custo aproximado de ${dolares(custo(m, a.uso))}, cobrado pel${pv.artigo} ${pv.empresa} na conta do usuário.`
    : `custo conforme a tabela de preços ${doProvedor(pv)}, cobrado na conta do usuário.`;
}

/** Documento completo em Markdown: cabeçalho, texto do modelo e apêndice. */
export function documento(i: Identificacao, texto: string, a: Apendice): string {
  return `${cabecalho(i)}\n\n${texto.trim()}\n\n${apendice(a)}\n`;
}

function dataBr(iso: string): string {
  const [ano, mes, dia] = iso.slice(0, 10).split("-");
  return `${dia}/${mes}/${ano}`;
}
