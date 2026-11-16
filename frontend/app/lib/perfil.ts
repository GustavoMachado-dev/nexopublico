/*
 * Account profile: options and limits, the same as ProfilePolicy in the backend. The states are a fixed list (they
 * do not come from the API references) so that registration works even when the references failed to load.
 */

export const MIN_AGE = 18;

export const STATES: { sigla: string; nome: string }[] = [
  ["AC", "Acre"], ["AL", "Alagoas"], ["AP", "Amapá"], ["AM", "Amazonas"], ["BA", "Bahia"], ["CE", "Ceará"],
  ["DF", "Distrito Federal"], ["ES", "Espírito Santo"], ["GO", "Goiás"], ["MA", "Maranhão"], ["MT", "Mato Grosso"],
  ["MS", "Mato Grosso do Sul"], ["MG", "Minas Gerais"], ["PA", "Pará"], ["PB", "Paraíba"], ["PR", "Paraná"],
  ["PE", "Pernambuco"], ["PI", "Piauí"], ["RJ", "Rio de Janeiro"], ["RN", "Rio Grande do Norte"],
  ["RS", "Rio Grande do Sul"], ["RO", "Rondônia"], ["RR", "Roraima"], ["SC", "Santa Catarina"], ["SP", "São Paulo"],
  ["SE", "Sergipe"], ["TO", "Tocantins"],
].map(([acronym, name]) => ({ sigla: acronym, nome: name }));

export const PROFILES: { valor: string; titulo: string }[] = [
  { valor: "ESTUDANTE", titulo: "Estudante" },
  { valor: "PESQUISADOR", titulo: "Pesquisador(a)" },
  { valor: "PROFESSOR", titulo: "Professor(a)" },
  { valor: "JORNALISTA", titulo: "Jornalista" },
  { valor: "SERVIDOR_PUBLICO", titulo: "Servidor(a) público(a)" },
  { valor: "CIDADAO", titulo: "Cidadão(ã)" },
  { valor: "OUTRO", titulo: "Outro" },
];

export const profileTitle = (value: string | null | undefined) => PROFILES.find((p) => p.valor === value)?.titulo ?? "—";

/** Latest birth date (YYYY-MM-DD) that reaches the minimum age on `today` (YYYY-MM-DD, Brasília time). */
export function maxBirth(today: string): string {
  const [a, m, d] = today.split("-");
  return `${Number(a) - MIN_AGE}-${m}-${d}`;
}
