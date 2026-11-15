package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Versão vigente dos Termos de uso e da Política de privacidade (a data de publicação). Mudar esta versão faz o
 * site pedir um novo aceite a todas as contas; a data também aparece nas duas páginas do site.
 */
public final class PrivacyPolicy {

    public static final String VERSION = "2026-10-22";

    private PrivacyPolicy() {}

    public static boolean currentAcceptance(String acceptedVersion) {
        return VERSION.equals(acceptedVersion);
    }
}
