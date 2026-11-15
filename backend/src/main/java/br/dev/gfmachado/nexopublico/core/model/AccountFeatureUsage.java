package br.dev.gfmachado.nexopublico.core.model;

/**
 * Usage das funcionalidades da conta, para as estatísticas agregadas do público (métricas de uso): contas que, no
 * momento da consulta, recebem alertas, têm relatórios com IA salvos ou têm chave de API ativa.
 */
public enum AccountFeatureUsage {
    /** Segue pelo menos um item e recebe os e-mails (frequência diferente de NENHUMA). */
    ALERTAS,
    /** Tem pelo menos um relatório com IA salvo. */
    RELATORIOS,
    /** Tem pelo menos uma chave de API ativa. */
    CHAVES
}
