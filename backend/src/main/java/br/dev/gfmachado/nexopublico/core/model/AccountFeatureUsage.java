package br.dev.gfmachado.nexopublico.core.model;

/**
 * Usage of account features, for the aggregate public statistics (usage metrics): accounts that, at query time,
 * receive alerts, have saved AI reports or have an active API key.
 */
public enum AccountFeatureUsage {
    /** Follows at least one item and receives the e-mails (frequency other than {@code NENHUMA}). */
    ALERTAS,
    /** Has at least one saved AI report. */
    RELATORIOS,
    /** Has at least one active API key. */
    CHAVES
}
