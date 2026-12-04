/**
 * Account profile: options and limits, the same as ProfilePolicy in the backend. The states are a fixed list (they
 * do not come from the API references) so that registration works even when the references failed to load.
 *
 * @module ~/lib/profile
 * @layer shared
 */

/** Minimum age to open an account, the same as `ProfilePolicy` in the backend. */
export const MIN_AGE = 18;

/** Brazilian states (UF) offered in the profile, plus abroad. */
export const STATES: { acronym: string; name: string }[] = [
  ["AC", "Acre"],
  ["AL", "Alagoas"],
  ["AP", "Amapá"],
  ["AM", "Amazonas"],
  ["BA", "Bahia"],
  ["CE", "Ceará"],
  ["DF", "Distrito Federal"],
  ["ES", "Espírito Santo"],
  ["GO", "Goiás"],
  ["MA", "Maranhão"],
  ["MT", "Mato Grosso"],
  ["MS", "Mato Grosso do Sul"],
  ["MG", "Minas Gerais"],
  ["PA", "Pará"],
  ["PB", "Paraíba"],
  ["PR", "Paraná"],
  ["PE", "Pernambuco"],
  ["PI", "Piauí"],
  ["RJ", "Rio de Janeiro"],
  ["RN", "Rio Grande do Norte"],
  ["RS", "Rio Grande do Sul"],
  ["RO", "Rondônia"],
  ["RR", "Roraima"],
  ["SC", "Santa Catarina"],
  ["SP", "São Paulo"],
  ["SE", "Sergipe"],
  ["TO", "Tocantins"],
].map(([acronym, name]) => ({ acronym, name }));

/** Usage profiles offered at registration. */
export const PROFILES: { value: string; title: string }[] = [
  { value: "ESTUDANTE", title: "Estudante" },
  { value: "PESQUISADOR", title: "Pesquisador(a)" },
  { value: "PROFESSOR", title: "Professor(a)" },
  { value: "JORNALISTA", title: "Jornalista" },
  { value: "SERVIDOR_PUBLICO", title: "Servidor(a) público(a)" },
  { value: "CIDADAO", title: "Cidadão(ã)" },
  { value: "OUTRO", title: "Outro" },
];

/**
 * Visible title of a usage profile value; "—" when unknown.
 *
 * @param value - Stored profile value.
 */
export const profileTitle = (value: string | null | undefined) => PROFILES.find((p) => p.value === value)?.title ?? "—";

/** Latest birth date (YYYY-MM-DD) that reaches the minimum age on `today` (YYYY-MM-DD, Brasília time). */
export function maxBirth(today: string): string {
  const [a, m, d] = today.split("-");
  return `${Number(a) - MIN_AGE}-${m}-${d}`;
}
