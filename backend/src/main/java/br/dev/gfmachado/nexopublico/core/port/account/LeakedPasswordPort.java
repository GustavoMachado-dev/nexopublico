package br.dev.gfmachado.nexopublico.core.port.account;

/**
 * Se a senha aparece em vazamentos conhecidos. A implementação consulta por k-anonimato (só o início do SHA-1 sai
 * do servidor) e, se o serviço não responder, devolve false: a indisponibilidade não impede o cadastro.
 */
public interface LeakedPasswordPort {

    boolean leaked(String password);
}
