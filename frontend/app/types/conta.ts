/** Tipos das rotas de conta (/interno/conta, chamadas pelo servidor do site). */

export type UsuarioConta = { id: number; email: string; criadoEm: string };

/** O token fica no cookie; nunca vai para a página. */
export type SessaoAberta = { sessao: string; expiraEm: string; usuario: UsuarioConta };

export type SessaoListada = { id: string; descricao: string | null; criadaEm: string; expiraEm: string; atual: boolean };
