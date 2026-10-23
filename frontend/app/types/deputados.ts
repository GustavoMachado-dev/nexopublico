/** Tipos do domínio deputados: listagem, perfil, gastos/votos/proposições do deputado, comparação. */
import type { DeputadoRef, FrenteRef, Indicador, OrgaoRef, Pagina, ProposicaoRef, ResultadoVotacao } from "./comum";
import type { Categoria } from "./gastos";

export type Metricas = {
  gasto: number;
  lancamentos: number;
  presencaVotacoes: Indicador;
  fidelidadePartidaria: Indicador;
  alinhamentoGoverno: Indicador;
  presencaReunioes: Indicador;
  proposicoesApresentadas: number;
  proposicoesTransformadas: number;
};

export type Medianas = {
  gasto: number | null;
  presencaVotacoes: number | null;
  fidelidadePartidaria: number | null;
  alinhamentoGoverno: number | null;
  presencaReunioes: number | null;
  proposicoesApresentadas: number | null;
};

export type DeputadoListagem = {
  id: number;
  nome: string;
  partido: string | null;
  uf: string | null;
  situacao: string | null;
  urlFoto: string | null;
  metricas: Metricas;
  /** Gasto mês a mês (reais) do ano mais recente com dados na legislatura; null sem gastos. */
  gastoMensal: { ano: number; valores: number[] } | null;
};

/** Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das medianas). */
export type Distribuicao = {
  legislatura: number;
  gasto: number[];
  presencaVotacoes: number[];
  fidelidadePartidaria: number[];
  alinhamentoGoverno: number[];
  presencaReunioes: number[];
  proposicoesApresentadas: number[];
};

export type Mandato = {
  legislatura: number;
  partido: string | null;
  uf: string | null;
  situacao: string | null;
  condicao: string | null;
  inicio: string | null;
  fim: string | null;
};

export type Perfil = {
  id: number;
  nome: string;
  nomeCivil: string | null;
  sexo: string | null;
  nascimento: string | null;
  falecimento: string | null;
  naturalidade: { uf: string | null; municipio: string | null } | null;
  email: string | null;
  website: string | null;
  redesSociais: string[];
  urlFoto: string | null;
  legislaturaInicial: number | null;
  legislaturaFinal: number | null;
  mandatoAtual: Mandato | null;
  legislatura: number;
  metricas: Metricas;
  comparacao: { camara: Medianas; partido: Medianas | null };
  frentes: number;
  comissoesAtuais: number;
  relatorias: number;
};

export type VotoDeputado = {
  votacaoId: string;
  data: string;
  orgao: string;
  descricao: string;
  proposicao: ProposicaoRef | null;
  voto: string;
  orientacaoPartido: string | null;
  orientacaoGoverno: string | null;
  divergiuDoPartido: boolean;
  aprovada: boolean | null;
  resultado: ResultadoVotacao | null;
};

export type Autoria = {
  proposicaoId: number;
  titulo: string;
  ementa: string | null;
  apresentacao: string | null;
  situacao: string | null;
  proponente: boolean;
  ordemAssinatura: number;
};

export type Atuacao = {
  legislatura: number;
  orgaos: { orgao: OrgaoRef; cargo: string | null; inicio: string | null; fim: string | null; atual: boolean }[];
  frentes: { frente: FrenteRef; cargo: string | null }[];
  relatorias: number;
};

export type Semelhante = { deputado: DeputadoRef; concordancia: number; votacoesEmComum: number };

export type ComparacaoDeputados = {
  legislatura: number;
  deputados: Perfil[];
  concordancia: { deputadoA: number; deputadoB: number; concordancia: number | null; votacoesEmComum: number }[];
  /** Ano dos gastos (null se não foi pedido). */
  ano: number | null;
  gastos: GastosComparados[];
};

export type GastosComparados = { deputadoId: number; porCategoria: Categoria[] };

export type GastosDeputado = {
  deputado: { id: number; nome: string };
  periodo: { ano: number; mes: number | null };
  resumo: { totalLiquido: number; lancamentos: number; medianaCamaraAnual: number | null };
  porCategoria: Categoria[];
  /** Os 12 meses do ano, mesmo com o filtro de mês. */
  porMes: { mes: number; total: number }[];
  lancamentos: Pagina<Lancamento>;
};

export type Lancamento = {
  data: string | null;
  mes: number;
  categoriaId: number;
  categoria: string;
  fornecedor: string | null;
  cnpjCpf: string | null;
  numDocumento: string | null;
  valorDocumento: number | null;
  valorGlosa: number | null;
  valorLiquido: number;
  urlDocumento: string | null;
  acimaDoPadrao: boolean;
};
