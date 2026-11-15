package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Lançamento da cota parlamentar já normalizado para gravação: ids da Câmara, siglas a resolver,
 * valores em centavos, CNPJ/CPF só com dígitos.
 *
 * @param stateCode           Sigla da UF ou null.
 * @param partyAcronym Sigla do partido na data, resolvida para id na gravação; pode ser null.
 */
public record AllowanceEntry(
        int       deputyChamberId,
        String    parliamentaryName,
        String    stateCode,
        String    partyAcronym,
        String    category,
        String    supplier,
        String    cnpjCpf,
        LocalDate documentDate,
        String    numDocumento,
        long      documentAmount,
        long      disallowedAmount,
        long      netAmount,
        int       year,
        int       month,
        int       installment,
        String    documentUrl
) {}
