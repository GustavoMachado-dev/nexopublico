/**
 * CSV no formato que o Excel em português abre direto: separador ";", BOM UTF-8 e quebra de linha CRLF.
 */

export type ColunaCsv<T> = { titulo: string; valor: (item: T) => string | number | boolean | null | undefined };

export function gerarCsv<T>(itens: readonly T[], colunas: readonly ColunaCsv<T>[]): string {
  const linhas = [colunas.map((c) => celula(c.titulo))];
  for (const item of itens) linhas.push(colunas.map((c) => celula(c.valor(item))));
  return "\uFEFF" + linhas.map((l) => l.join(";")).join("\r\n") + "\r\n";
}

function celula(valor: string | number | boolean | null | undefined): string {
  if (valor == null) return "";
  // Números com vírgula decimal, como o Excel brasileiro espera.
  let texto = typeof valor === "number" ? String(valor).replace(".", ",") : String(valor);
  // Texto que começa com = + - @ (ou tabulação e retorno) a planilha executa como fórmula; o apóstrofo o mantém
  // como texto. Números negativos não passam aqui: são números, não texto vindo dos dados.
  if (typeof valor !== "number" && /^[=+\-@\t\r]/.test(texto)) texto = `'${texto}`;
  return /[";\r\n]/.test(texto) ? `"${texto.replace(/"/g, '""')}"` : texto;
}

/** Dispara o download no navegador. */
export function baixarCsv(nomeArquivo: string, conteudo: string) {
  const url = URL.createObjectURL(new Blob([conteudo], { type: "text/csv;charset=utf-8" }));
  const a = document.createElement("a");
  a.href = url;
  a.download = nomeArquivo.endsWith(".csv") ? nomeArquivo : `${nomeArquivo}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
