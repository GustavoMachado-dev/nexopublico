/**
 * Formatação no padrão brasileiro: R$ 1.234,56 · 12.345 · 87,3% · 31/05/2024. Valores ausentes viram "—".
 * Tudo determinístico (sem fuso do navegador), para o HTML do servidor e o do navegador coincidirem.
 */

const ABSENT = "—";

const fmtCurrency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const fmtWholeCurrency = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  maximumFractionDigits: 0,
});
const fmtOneDecimal = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
const fmtFixedOneDecimal = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const fmtNumber = new Intl.NumberFormat("pt-BR");
const fmtDateTimeBrasilia = new Intl.DateTimeFormat("en-US", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

type Value = number | null | undefined;

export function currency(v: Value): string {
  return v == null ? ABSENT : fmtCurrency.format(v);
}

/** Sem centavos, para totais grandes: "R$ 239.270.891". */
export function wholeCurrency(v: Value): string {
  return v == null ? ABSENT : fmtWholeCurrency.format(v);
}

/**
 * Para eixos e rótulos curtos: "R$ 2,3 mi", "R$ 850 mil". Feito à mão porque a notação compacta do Intl
 * muda entre versões do ICU (Node e navegador davam "R$ 2,0 mi" e "R$ 2 mi"), o que quebra a hidratação.
 */
export function compactCurrency(v: Value): string {
  if (v == null) return ABSENT;
  const abs = Math.abs(v);
  const [divisor, suffix] = abs >= 1e9 ? [1e9, " bi"] : abs >= 1e6 ? [1e6, " mi"] : abs >= 1e3 ? [1e3, " mil"] : [1, ""];
  // Sempre uma casa em mil, mi e bi ("R$ 486,0 mil"): valores lado a lado com o mesmo formato.
  return divisor === 1 ? `R$\u00a0${fmtOneDecimal.format(Math.round(v))}` : `R$\u00a0${fmtFixedOneDecimal.format(v / divisor)}${suffix}`;
}

export function number(v: Value): string {
  return v == null ? ABSENT : fmtNumber.format(v);
}

/** Percentual que já vem de 0 a 100 (como na API): 87.25 → "87,3%". */
export function percentage(v: Value, decimals = 1): string {
  if (v == null) return ABSENT;
  return `${v.toLocaleString("pt-BR", { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}%`;
}

/** Fração de 0 a 1 como percentual: 0.873 → "87,3%". */
export function fraction(v: Value, decimals = 1): string {
  return v == null ? ABSENT : percentage(v * 100, decimals);
}

/** Índice de 0 a 1 com duas casas: 0.781 → "0,78". */
export function index(v: Value): string {
  return v == null ? ABSENT : v.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Número com casas fixas, com sinal quando negativo: -0.25 → "−0,25". */
export function decimal(v: Value, decimals = 2): string {
  if (v == null) return ABSENT;
  const text = Math.abs(v).toLocaleString("pt-BR", { minimumFractionDigits: decimals, maximumFractionDigits: decimals });
  return v < 0 && Number(text.replace(",", ".")) !== 0 ? `−${text}` : text;
}

/** "2024-05-31" ou "2024-05-31T10:00:00" → "31/05/2024", sem conversão de fuso. */
export function data(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const [a, m, d] = iso.slice(0, 10).split("-");
  return d && m && a ? `${d}/${m}/${a}` : ABSENT;
}

/** "2024-05-31T10:05:00" → "31/05/2024 10:05" (hora local da Câmara, como vem da API). */
export function dateTime(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const hour = iso.length >= 16 ? iso.slice(11, 16) : "";
  return hour && hour !== "00:00" ? `${data(iso)} ${hour}` : data(iso);
}

/** Instante com fuso (ex.: "2026-10-12T23:55:44Z") no horário de Brasília: "12/10/2026 20:55". */
export function instant(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return ABSENT;
  // Montado pelas partes (e não pelo texto do Intl) para sair igual no servidor e no navegador.
  const p = Object.fromEntries(fmtDateTimeBrasilia.formatToParts(d).map((x) => [x.type, x.value]));
  return `${p.day}/${p.month}/${p.year} ${p.hour}:${p.minute}`;
}

export const MONTHS = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];
export const FULL_MONTHS = [
  "janeiro",
  "fevereiro",
  "março",
  "abril",
  "maio",
  "junho",
  "julho",
  "agosto",
  "setembro",
  "outubro",
  "novembro",
  "dezembro",
];

/** "2023-03-01" → "mar/2023". */
export function monthYear(iso: string | null | undefined): string {
  if (!iso) return ABSENT;
  const [a, m] = iso.split("-");
  return `${MONTHS[Number(m) - 1]}/${a}`;
}

/** CNPJ (14 dígitos) ou CPF (11 dígitos) com máscara; outros valores ficam como vieram. */
export function cnpjCpf(v: string | null | undefined): string {
  if (!v) return ABSENT;
  const d = v.replace(/\D/g, "");
  if (d.length === 14) return d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, "$1.$2.$3/$4-$5");
  if (d.length === 11) return d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4");
  return v;
}

/** Tamanho de arquivo: "6,5 MB", "21 kB". */
export function bytes(n: Value): string {
  if (n == null) return ABSENT;
  if (n < 1000) return `${n} B`;
  const [value, unit] = n < 1e6 ? [n / 1e3, "kB"] : n < 1e9 ? [n / 1e6, "MB"] : [n / 1e9, "GB"];
  return `${value.toLocaleString("pt-BR", { maximumFractionDigits: value < 10 ? 1 : 0 })} ${unit}`;
}

/** Documento de pessoa física (CPF, 11 dígitos): a página não é indexada nem tem prévia de compartilhamento. */
export function isCpf(v: string | null | undefined): boolean {
  return (v ?? "").replace(/\D/g, "").length === 11;
}

/** "1 votação" / "2 votações". */
export function plural(n: number, singular: string, pluralForm: string): string {
  return `${number(n)} ${n === 1 ? singular : pluralForm}`;
}

/** Nome para exibição quando a API não tem o nome do deputado. */
export function deputyName(d: { id: number; nome: string | null }): string {
  return d.nome ?? `Deputado ${d.id}`;
}

/** "PT-SP", "PT" ou "" conforme o que houver. */
export function partyState(d: { partido: string | null; uf: string | null }): string {
  return [d.partido, d.uf].filter(Boolean).join("-");
}

/** Categorias da Câmara vêm em maiúsculas e às vezes com ponto final: "COMBUSTÍVEIS E LUBRIFICANTES." */
export function category(name: string): string {
  const clean = name
    .trim()
    .replace(/\.$/, "")
    .replace(/\s*,\s*/g, ", ")
    .toLocaleLowerCase("pt-BR")
    // Siglas que a caixa baixa apagaria ("passagem aérea - sigepa").
    .replace(/\b(sigepa|rpa)\b/g, (s) => s.toLocaleUpperCase("pt-BR"));
  return clean.charAt(0).toLocaleUpperCase("pt-BR") + clean.slice(1);
}

/** "Frente Parlamentar Mista em Defesa da Saúde" → "Em Defesa da Saúde" (o prefixo se repete em todas). */
export function frontTitle(title: string): string {
  const short = title.replace(/^Frente Parlamentar( Mista)?( do Congresso Nacional)?\s*/i, "").trim();
  return short ? short.charAt(0).toLocaleUpperCase("pt-BR") + short.slice(1) : title;
}
