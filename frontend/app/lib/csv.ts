/**
 * CSV in the format that Portuguese-locale Excel opens directly: ";" separator, UTF-8 BOM and CRLF line breaks.
 */

export type CsvColumn<T> = { titulo: string; valor: (item: T) => string | number | boolean | null | undefined };

export function generateCsv<T>(items: readonly T[], columns: readonly CsvColumn<T>[]): string {
  const rows = [columns.map((c) => cell(c.titulo))];
  for (const item of items) rows.push(columns.map((c) => cell(c.valor(item))));
  return "\uFEFF" + rows.map((l) => l.join(";")).join("\r\n") + "\r\n";
}

function cell(value: string | number | boolean | null | undefined): string {
  if (value == null) return "";
  // Numbers with a decimal comma, as Brazilian Excel expects.
  let text = typeof value === "number" ? String(value).replace(".", ",") : String(value);
  // Text starting with = + - @ (or tab and carriage return) is run as a formula by the spreadsheet; the apostrophe
  // keeps it as text. Negative numbers do not go through here: they are numbers, not text coming from the data.
  if (typeof value !== "number" && /^[=+\-@\t\r]/.test(text)) text = `'${text}`;
  return /[";\r\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text;
}

/** Triggers the download of a text in the browser. */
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
