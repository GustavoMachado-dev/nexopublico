package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Optional;

/**
 * Política de senha (NIST SP 800-63B): de {@value #MINIMO} a {@value #MAXIMO} caracteres, sem regras de
 * composição. Senhas que aparecem em vazamentos conhecidos são recusadas à parte (SenhaVazadaPorta).
 */
public final class PoliticaSenha {

    public static final int MINIMO = 10;
    public static final int MAXIMO = 128;

    private PoliticaSenha() {}

    /** Mensagem do problema, ou vazio se a senha atende à política. Conta caracteres, não bytes. */
    public static Optional<String> problema(String senha) {
        if (senha == null) return Optional.of("Informe uma senha.");
        int tamanho = senha.codePointCount(0, senha.length());
        if (tamanho < MINIMO) return Optional.of("A senha precisa ter pelo menos " + MINIMO + " caracteres.");
        if (tamanho > MAXIMO) return Optional.of("A senha pode ter no máximo " + MAXIMO + " caracteres.");
        if (senha.isBlank()) return Optional.of("A senha não pode ser só espaços.");
        return Optional.empty();
    }
}
