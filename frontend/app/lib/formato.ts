/**
 * Formatação no padrão brasileiro: R$ 1.234,56 · 12.345 · 87,3% · 31/05/2024. Valores ausentes viram "—".
 * Tudo determinístico (sem fuso do navegador), para o HTML do servidor e o do navegador coincidirem.
 */

const AUSENTE = "—";

const fmtMoeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const fmtMoedaInteira = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
  maximumFractionDigits: 0,
});
const fmtUmaCasa = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
const fmtUmaCasaFixa = new Intl.NumberFormat("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const fmtNumero = new Intl.NumberFormat("pt-BR");
const fmtDataHoraBrasilia = new Intl.DateTimeFormat("en-US", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
});

type Valor = number | null | undefined;

export function moeda(v: Valor): string {
  return v == null ? AUSENTE : fmtMoeda.format(v);
}

/** Sem centavos, para totais grandes: "R$ 239.270.891". */
export function moedaInteira(v: Valor): string {
  return v == null ? AUSENTE : fmtMoedaInteira.format(v);
}

/**
 * Para eixos e rótulos curtos: "R$ 2,3 mi", "R$ 850 mil". Feito à mão porque a notação compacta do Intl
 * muda entre versões do ICU (Node e navegador davam "R$ 2,0 mi" e "R$ 2 mi"), o que quebra a hidratação.
 */
export function moedaCompacta(v: Valor): string {
  if (v == null) return AUSENTE;
  const abs = Math.abs(v);
  const [divisor, sufixo] = abs >= 1e9 ? [1e9, " bi"] : abs >= 1e6 ? [1e6, " mi"] : abs >= 1e3 ? [1e3, " mil"] : [1, ""];
  // Sempre uma casa em mil, mi e bi ("R$ 486,0 mil"): valores lado a lado com o mesmo formato.
  return divisor === 1 ? `R$\u00a0${fmtUmaCasa.format(Math.round(v))}` : `R$\u00a0${fmtUmaCasaFixa.format(v / divisor)}${sufixo}`;
}

export function numero(v: Valor): string {
  return v == null ? AUSENTE : fmtNumero.format(v);
}

/** Percentual que já vem de 0 a 100 (como na API): 87.25 → "87,3%". */
export function percentual(v: Valor, casas = 1): string {
  if (v == null) return AUSENTE;
  return `${v.toLocaleString("pt-BR", { minimumFractionDigits: casas, maximumFractionDigits: casas })}%`;
}

/** Fração de 0 a 1 como percentual: 0.873 → "87,3%". */
export function fracao(v: Valor, casas = 1): string {
  return v == null ? AUSENTE : percentual(v * 100, casas);
}

/** Índice de 0 a 1 com duas casas: 0.781 → "0,78". */
export function indice(v: Valor): string {
  return v == null ? AUSENTE : v.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Número com casas fixas, com sinal quando negativo: -0.25 → "−0,25". */
export function decimal(v: Valor, casas = 2): string {
  if (v == null) return AUSENTE;
  const texto = Math.abs(v).toLocaleString("pt-BR", { minimumFractionDigits: casas, maximumFractionDigits: casas });
  return v < 0 && Number(texto.replace(",", ".")) !== 0 ? `−${texto}` : texto;
}

/** "2024-05-31" ou "2024-05-31T10:00:00" → "31/05/2024", sem conversão de fuso. */
export function data(iso: string | null | undefined): string {
  if (!iso) return AUSENTE;
  const [a, m, d] = iso.slice(0, 10).split("-");
  return d && m && a ? `${d}/${m}/${a}` : AUSENTE;
}

/** "2024-05-31T10:05:00" → "31/05/2024 10:05" (hora local da Câmara, como vem da API). */
export function dataHora(iso: string | null | undefined): string {
  if (!iso) return AUSENTE;
  const hora = iso.length >= 16 ? iso.slice(11, 16) : "";
  return hora && hora !== "00:00" ? `${data(iso)} ${hora}` : data(iso);
}

/** Instante com fuso (ex.: "2026-10-12T23:55:44Z") no horário de Brasília: "12/10/2026 20:55". */
export function instante(iso: string | null | undefined): string {
  if (!iso) return AUSENTE;
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return AUSENTE;
  // Montado pelas partes (e não pelo texto do Intl) para sair igual no servidor e no navegador.
  const p = Object.fromEntries(fmtDataHoraBrasilia.formatToParts(d).map((x) => [x.type, x.value]));
  return `${p.day}/${p.month}/${p.year} ${p.hour}:${p.minute}`;
}

export const MESES = ["jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez"];
export const MESES_COMPLETOS = [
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
export function mesAno(iso: string | null | undefined): string {
  if (!iso) return AUSENTE;
  const [a, m] = iso.split("-");
  return `${MESES[Number(m) - 1]}/${a}`;
}

/** CNPJ (14 dígitos) ou CPF (11 dígitos) com máscara; outros valores ficam como vieram. */
export function cnpjCpf(v: string | null | undefined): string {
  if (!v) return AUSENTE;
  const d = v.replace(/\D/g, "");
  if (d.length === 14) return d.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, "$1.$2.$3/$4-$5");
  if (d.length === 11) return d.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, "$1.$2.$3-$4");
  return v;
}

/** Tamanho de arquivo: "6,5 MB", "21 kB". */
export function bytes(n: Valor): string {
  if (n == null) return AUSENTE;
  if (n < 1000) return `${n} B`;
  const [valor, unidade] = n < 1e6 ? [n / 1e3, "kB"] : n < 1e9 ? [n / 1e6, "MB"] : [n / 1e9, "GB"];
  return `${valor.toLocaleString("pt-BR", { maximumFractionDigits: valor < 10 ? 1 : 0 })} ${unidade}`;
}

/** Documento de pessoa física (CPF, 11 dígitos): a página não é indexada nem tem prévia de compartilhamento. */
export function ehCpf(v: string | null | undefined): boolean {
  return (v ?? "").replace(/\D/g, "").length === 11;
}

/** "1 votação" / "2 votações". */
export function plural(n: number, singular: string, pluralForma: string): string {
  return `${numero(n)} ${n === 1 ? singular : pluralForma}`;
}

/** Nome para exibição quando a API não tem o nome do deputado. */
export function nomeDeputado(d: { id: number; nome: string | null }): string {
  return d.nome ?? `Deputado ${d.id}`;
}

/** "PT-SP", "PT" ou "" conforme o que houver. */
export function partidoUf(d: { partido: string | null; uf: string | null }): string {
  return [d.partido, d.uf].filter(Boolean).join("-");
}

/** Categorias da Câmara vêm em maiúsculas e às vezes com ponto final: "COMBUSTÍVEIS E LUBRIFICANTES." */
export function categoria(nome: string): string {
  const limpo = nome
    .trim()
    .replace(/\.$/, "")
    .replace(/\s*,\s*/g, ", ")
    .toLocaleLowerCase("pt-BR")
    // Siglas que a caixa baixa apagaria ("passagem aérea - sigepa").
    .replace(/\b(sigepa|rpa)\b/g, (s) => s.toLocaleUpperCase("pt-BR"));
  return limpo.charAt(0).toLocaleUpperCase("pt-BR") + limpo.slice(1);
}

/** "Frente Parlamentar Mista em Defesa da Saúde" → "Em Defesa da Saúde" (o prefixo se repete em todas). */
export function tituloFrente(titulo: string): string {
  const curto = titulo.replace(/^Frente Parlamentar( Mista)?( do Congresso Nacional)?\s*/i, "").trim();
  return curto ? curto.charAt(0).toLocaleUpperCase("pt-BR") + curto.slice(1) : titulo;
}
