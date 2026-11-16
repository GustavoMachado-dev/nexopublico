package br.dev.gfmachado.nexopublico.core.model;

/**
 * What a verification code is for. The code goes into the HMAC together with the purpose: a code issued for one
 * purpose does not work for another. Registration uses {@code conta.cadastro_pendente}; sign-in does not require a
 * code (decision D-4).
 */
public enum VerificationPurpose {
    CADASTRO,
    RECUPERACAO,
    TROCA_EMAIL,
    EXCLUSAO
}
