/** Tipos das rotas de conta (/interno/conta, chamadas pelo servidor do site). */

/** Perfil da conta; nascimento em AAAA-MM-DD; perfil: um dos valores de PERFIS (lib/perfil.ts). */
export type PerfilConta = { nome: string; nascimento: string; uf: string; perfil: string };

/**
 * perfil null: conta criada antes do perfil. aceitePendente: a conta não aceitou a versão vigente dos termos. Nos
 * dois casos, a área da conta leva ao formulário de perfil antes de qualquer outra coisa.
 */
export type UsuarioConta = {
  id: number;
  email: string;
  criadoEm: string;
  perfil: PerfilConta | null;
  aceitePendente: boolean;
  aceiteVersao: string | null;
  aceiteEm: string | null;
};

/** Conta que ainda precisa completar o perfil ou aceitar os termos vigentes. */
export const contaIncompleta = (u: UsuarioConta) => !u.perfil || u.aceitePendente;

/** O token fica no cookie; nunca vai para a página. */
export type SessaoAberta = { sessao: string; expiraEm: string; usuario: UsuarioConta };

export type SessaoListada = { id: string; descricao: string | null; criadaEm: string; expiraEm: string; atual: boolean };

/** Itens que uma conta pode seguir para receber alertas por e-mail. */
export type TipoSeguimento = "DEPUTADO" | "PROPOSICAO" | "TEMA" | "PLENARIO";

/** alvo: id da Câmara; vazio no Plenário. nome: null se o item deixou de existir na base. */
export type ItemSeguido = { tipo: TipoSeguimento; alvo: string; nome: string | null; desde: string };

export type FrequenciaAlertas = "DIARIA" | "SEMANAL" | "NENHUMA";

export type Seguindo = { frequencia: FrequenciaAlertas; itens: ItemSeguido[]; maximo: number };

export type RelatorioResumo = { id: number; titulo: string; modelo: string; criadoEm: string };

/** texto: o documento completo em Markdown (identificação, texto do modelo e apêndice). */
export type RelatorioSalvo = {
  id: number;
  titulo: string;
  pedido: string;
  recortes: { fonte: string; carga: string | null }[];
  modelo: string;
  esforco: string | null;
  versaoSistema: string;
  texto: string;
  uso: Record<string, number | null> | null;
  criadoEm: string;
};

/** Chave de API pessoal, sem o segredo; prefixo: início da chave, para reconhecê-la. */
export type ChaveApiConta = { id: number; nome: string; prefixo: string; criadaEm: string; ultimoUso: string | null };

/** Uso das chaves de API da conta (painel de uso). */
export type UsoDia = { dia: string; requisicoes: number };
export type UsoChave = { id: number; nome: string; prefixo: string; total: number; serie: UsoDia[] };
export type UsoConta = { dias: number; total: number; chaves: UsoChave[] };
