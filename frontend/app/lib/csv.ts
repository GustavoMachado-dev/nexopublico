/**
 * CSV no formato que o Excel em português abre direto: separador ";", BOM UTF-8 e quebra de linha CRLF.
 */

export type CsvColumn<T> = { titulo: string; valor: (item: T) => string | number | boolean | null | undefined };

export function generateCsv<T>(items: readonly T[], columns: readonly CsvColumn<T>[]): string {
  const rows = [columns.map((c) => cell(c.titulo))];
  for (const item of items) rows.push(columns.map((c) => cell(c.valor(item))));
  return "\uFEFF" + rows.map((l) => l.join(";")).join("\r\n") + "\r\n";
}

function cell(value: string | number | boolean | null | undefined): string {
  if (value == null) return "";
  // Números com vírgula decimal, como o Excel brasileiro espera.
  let text = typeof value === "number" ? String(value).replace(".", ",") : String(value);
  // Texto que começa com = + - @ (ou tabulação e retorno) a planilha executa como fórmula; o apóstrofo o mantém
  // como texto. Números negativos não passam aqui: são números, não texto vindo dos dados.
  if (typeof value !== "number" && /^[=+\-@\t\r]/.test(text)) text = `'${text}`;
  return /[";\r\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
}

/** Dispara o download de um texto no navegador. */
export function downloadFile(fileName: string, content: string, kind: string) {
  const url = URL.createObjectURL(new Blob([content], { type: kind }));
  const a = document.createElement("a");
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function downloadCsv(fileName: string, content: string) {
  downloadFile(fileName.endsWith(".csv") ? fileName : `${fileName}.csv`, content, "text/csv;charset=utf-8");
}
