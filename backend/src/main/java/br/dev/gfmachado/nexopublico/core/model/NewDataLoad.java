package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Data de abertura de uma carga (linha de controle.carga).
 *
 * @param origem            URL do arquivo ou endpoint.
 * @param versaoMapeamento  Versão do conversor Raw → modelo usada.
 * @param hashConteudo      SHA-256 do arquivo; null para cargas pela API.
 * @param arquivoBruto      Caminho do bruto guardado fora do banco; pode ser null.
 */
public record NewDataLoad(
        LoadSource fonte,
        String     recurso,
        String     origem,
        int        versaoMapeamento,
        LocalDate  referenciaInicio,
        LocalDate  referenciaFim,
        byte[]     hashConteudo,
        String     arquivoBruto
) {

    public enum LoadSource { ARQUIVO_ANUAL, API, SOB_DEMANDA }
}
