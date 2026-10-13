package br.dev.gfmachado.nexopublico.core.model;

/**
 * Identificação mínima de um deputado.
 *
 * @param id               Id interno.
 * @param idCamara         Id na API da Câmara (é o id exposto na API pública).
 * @param nomeParlamentar  Nome parlamentar.
 */
public record DeputadoResumo(int id, int idCamara, String nomeParlamentar) {}
