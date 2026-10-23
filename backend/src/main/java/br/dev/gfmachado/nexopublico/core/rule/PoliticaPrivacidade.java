package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Versão vigente dos Termos de uso e da Política de privacidade (a data de publicação). Mudar esta versão faz o
 * site pedir um novo aceite a todas as contas; a data também aparece nas duas páginas do site.
 */
public final class PoliticaPrivacidade {

    public static final String VERSAO = "2026-10-22";

    private PoliticaPrivacidade() {}

    public static boolean aceiteVigente(String versaoAceita) {
        return VERSAO.equals(versaoAceita);
    }
}
