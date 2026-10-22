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
