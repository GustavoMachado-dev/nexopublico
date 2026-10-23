/** Tipos do domínio referências: valores de filtro, busca global e situação das cargas. */
import type { Item } from "./comum";

export type Referencias = {
  legislaturas: { id: number; inicio: string; fim: string | null }[];
  legislaturaAtual: number;
  ufs: Item[];
  partidos: Item[];
  temas: Item[];
  categoriasDespesa: Item[];
  tiposProposicao: Item[];
  situacoesProposicao: Item[];
  tiposEvento: Item[];
  comissoes: Item[];
};

export type Busca = {
  texto: string;
  deputados: Item[];
  proposicoes: Item[];
  partidos: Item[];
  orgaos: Item[];
  frentes: Item[];
  fornecedores: Item[];
};

export type SituacaoDados = {
  /** Última carga concluída de cada conjunto: URL e SHA-256 do arquivo da Câmara (sha256 nulo nas cargas pela API). */
  cargas: {
    recurso: string;
    ano: number | null;
    concluidaEm: string | null;
    linhas: number | null;
    cargaId: number;
    origem: string | null;
    sha256: string | null;
  }[];
  totais: {
    deputados: number;
    proposicoes: number;
    votacoes: number;
    votos: number;
    despesas: number;
    eventos: number;
  };
  /** Dados mais recentes da base: referência dos períodos padrão (a API os usa quando a consulta não informa). */
  datas: { ultimaVotacao: string | null; ultimoEvento: string | null; anoDespesas: number | null; anoTramitacoes: number | null };
};

/** Situação de um alvo da Câmara (API ou portal de arquivos), verificada a cada 5 minutos pelo backend. */
export type EstadoAlvo = {
  estado: "ONLINE" | "LENTA" | "INSTAVEL" | "FORA" | "SEM_DADOS";
  desde: string | null;
  verificadoEm: string | null;
  latenciaMs: number | null;
  detalhe: string | null;
  respondeuEm: string | null;
  /** Quando a Câmara publicou os arquivos em massa pela última vez (só nos arquivos). */
  publicadoEm: string | null;
};

/** Arquivo com a carga recusada (motivo FORMATO ou SANIDADE) ou com aviso de cabeçalho (motivo null). */
export type Pendencia = {
  recurso: string;
  ano: number | null;
  quando: string;
  motivo: "FORMATO" | "SANIDADE" | null;
  mensagem: string | null;
  ultimaBoaEm: string | null;
};

export type SituacaoFonte = {
  api: EstadoAlvo;
  arquivos: EstadoAlvo;
  dadosAtualizadosEm: string | null;
  recusas: Pendencia[];
  avisos: Pendencia[];
};

/** Visitas: navegadores distintos por dia; num período maior, a soma dos dias. Páginas: páginas servidas. */
export type PeriodoVisitas = { inicio: string | null; visitas: number; paginas: number };

export type Visitas = {
  hoje: PeriodoVisitas;
  semana: PeriodoVisitas;
  mes: PeriodoVisitas;
  ano: PeriodoVisitas;
  total: PeriodoVisitas;
  /** Primeiro dia com contagem. */
  desde: string | null;
  origens: OrigensVisitas;
};

/**
 * Últimos 30 dias. Origem: host do Referer da primeira página do dia de cada navegador; "" = direta ou
 * desconhecida; "*" = outras (abaixo de minimoPorOrigem no período, ou acima do teto diário de origens).
 */
export type OrigensVisitas = {
  inicio: string;
  fim: string;
  minimoPorOrigem: number;
  visitas: { tipo: "pagina" | "incorporado"; origem: string; visitas: number }[];
  arquivos: { tipo: "imagem" | "sitemap" | "feed" | "download"; detalhe: string; requisicoes: number }[];
};

/**
 * Público cadastrado: contas com perfil completo por UF, faixa etária e perfil de uso. Grupos com menos de 5 contas
 * vêm somados em OUTROS; total null quando há menos de 5 contas (nada publicado).
 */
export type Publico = {
  total: number | null;
  porUf: GrupoPublico[];
  porFaixa: GrupoPublico[];
  porPerfil: GrupoPublico[];
  /** Contas que usam cada funcionalidade, nos mesmos recortes; contas null abaixo do limiar. */
  uso?: UsoPublico[];
};

export type UsoPublico = { acao: "ALERTAS" | "RELATORIOS" | "CHAVES"; contas: number | null; porUf: GrupoPublico[]; porFaixa: GrupoPublico[]; porPerfil: GrupoPublico[] };

export type GrupoPublico = { grupo: string; contas: number };
