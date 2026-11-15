package br.dev.gfmachado.nexopublico.core.model;

/**
 * Para que serve um código de verificação. O código entra no HMAC junto com a finalidade: um código de uma
 * finalidade não serve para outra. O cadastro usa conta.cadastro_pendente; a entrada não pede código (decisão D-4).
 */
public enum VerificationPurpose {
    CADASTRO,
    RECUPERACAO,
    TROCA_EMAIL,
    EXCLUSAO
}
