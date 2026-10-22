/*
 * Perfil da conta: opções e limites, iguais aos de PoliticaPerfil no backend. As UFs são uma lista fixa (não vêm
 * das referências da API) para o cadastro funcionar mesmo quando as referências não carregaram.
 */

export const IDADE_MINIMA = 13;

export const UFS: { sigla: string; nome: string }[] = [
  ["AC", "Acre"], ["AL", "Alagoas"], ["AP", "Amapá"], ["AM", "Amazonas"], ["BA", "Bahia"], ["CE", "Ceará"],
  ["DF", "Distrito Federal"], ["ES", "Espírito Santo"], ["GO", "Goiás"], ["MA", "Maranhão"], ["MT", "Mato Grosso"],
  ["MS", "Mato Grosso do Sul"], ["MG", "Minas Gerais"], ["PA", "Pará"], ["PB", "Paraíba"], ["PR", "Paraná"],
  ["PE", "Pernambuco"], ["PI", "Piauí"], ["RJ", "Rio de Janeiro"], ["RN", "Rio Grande do Norte"],
  ["RS", "Rio Grande do Sul"], ["RO", "Rondônia"], ["RR", "Roraima"], ["SC", "Santa Catarina"], ["SP", "São Paulo"],
  ["SE", "Sergipe"], ["TO", "Tocantins"],
].map(([sigla, nome]) => ({ sigla, nome }));

export const PERFIS: { valor: string; titulo: string; descricao: string }[] = [
  { valor: "ESTUDANTE", titulo: "Estudante", descricao: "Ensino médio, graduação ou pós" },
  { valor: "PESQUISADOR", titulo: "Pesquisador(a)", descricao: "Pesquisa acadêmica ou independente" },
  { valor: "PROFESSOR", titulo: "Professor(a)", descricao: "Uso em aulas e materiais" },
  { valor: "JORNALISTA", titulo: "Jornalista", descricao: "Reportagem e checagem" },
  { valor: "SERVIDOR_PUBLICO", titulo: "Servidor(a) público(a)", descricao: "Trabalho no setor público" },
  { valor: "CIDADAO", titulo: "Cidadão(ã)", descricao: "Acompanhar o mandato de quem elegeu" },
  { valor: "OUTRO", titulo: "Outro", descricao: "Nenhuma das opções acima" },
];

export const tituloPerfil = (valor: string | null | undefined) => PERFIS.find((p) => p.valor === valor)?.titulo ?? "—";

/** Data máxima de nascimento (AAAA-MM-DD) para ter a idade mínima em `hoje` (AAAA-MM-DD, Brasília). */
export function nascimentoMaximo(hoje: string): string {
  const [a, m, d] = hoje.split("-");
  return `${Number(a) - IDADE_MINIMA}-${m}-${d}`;
}
