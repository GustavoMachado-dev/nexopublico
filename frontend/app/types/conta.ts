/** Tipos das rotas de conta (/interno/conta, chamadas pelo servidor do site). */

/** Perfil da conta; nascimento em AAAA-MM-DD; perfil: um dos valores de PERFIS (lib/perfil.ts). */
export type PerfilConta = { nome: string; nascimento: string; uf: string; perfil: string };

/** perfil null: conta criada antes do perfil; a área da conta pede para completá-lo. */
export type UsuarioConta = { id: number; email: string; criadoEm: string; perfil: PerfilConta | null };

/** O token fica no cookie; nunca vai para a página. */
export type SessaoAberta = { sessao: string; expiraEm: string; usuario: UsuarioConta };

export type SessaoListada = { id: string; descricao: string | null; criadaEm: string; expiraEm: string; atual: boolean };
