/*
 * Perfil da conta: opções e limites, iguais aos de PoliticaPerfil no backend. As UFs são uma lista fixa (não vêm
 * das referências da API) para o cadastro funcionar mesmo quando as referências não carregaram.
 */

export const IDADE_MINIMA = 18;

export const UFS: { sigla: string; nome: string }[] = [
  ["AC", "Acre"], ["AL", "Alagoas"], ["AP", "Amapá"], ["AM", "Amazonas"], ["BA", "Bahia"], ["CE", "Ceará"],
  ["DF", "Distrito Federal"], ["ES", "Espírito Santo"], ["GO", "Goiás"], ["MA", "Maranhão"], ["MT", "Mato Grosso"],
  ["MS", "Mato Grosso do Sul"], ["MG", "Minas Gerais"], ["PA", "Pará"], ["PB", "Paraíba"], ["PR", "Paraná"],
  ["PE", "Pernambuco"], ["PI", "Piauí"], ["RJ", "Rio de Janeiro"], ["RN", "Rio Grande do Norte"],
  ["RS", "Rio Grande do Sul"], ["RO", "Rondônia"], ["RR", "Roraima"], ["SC", "Santa Catarina"], ["SP", "São Paulo"],
  ["SE", "Sergipe"], ["TO", "Tocantins"],
].map(([sigla, nome]) => ({ sigla, nome }));

export const PERFIS: { valor: string; titulo: string }[] = [
  { valor: "ESTUDANTE", titulo: "Estudante" },
  { valor: "PESQUISADOR", titulo: "Pesquisador(a)" },
  { valor: "PROFESSOR", titulo: "Professor(a)" },
  { valor: "JORNALISTA", titulo: "Jornalista" },
  { valor: "SERVIDOR_PUBLICO", titulo: "Servidor(a) público(a)" },
  { valor: "CIDADAO", titulo: "Cidadão(ã)" },
  { valor: "OUTRO", titulo: "Outro" },
];

export const tituloPerfil = (valor: string | null | undefined) => PERFIS.find((p) => p.valor === valor)?.titulo ?? "—";

/** Data máxima de nascimento (AAAA-MM-DD) para ter a idade mínima em `hoje` (AAAA-MM-DD, Brasília). */
export function nascimentoMaximo(hoje: string): string {
  const [a, m, d] = hoje.split("-");
  return `${Number(a) - IDADE_MINIMA}-${m}-${d}`;
}
