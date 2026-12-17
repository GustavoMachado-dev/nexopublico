package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Current version of the Terms of Use and the Privacy Policy (the publication date). Changing this version makes
 * the site ask every account for a new acceptance; the date also appears on both site pages.
 */
public final class PrivacyPolicy {

    public static final String VERSION = "2026-12-16";

    private PrivacyPolicy() {}

    /** Whether the version the account accepted is the current one. */
    public static boolean currentAcceptance(String acceptedVersion) {
        return VERSION.equals(acceptedVersion);
    }
}
