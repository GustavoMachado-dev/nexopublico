package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Allowance (CEAP) expense entry already normalized for persistence: Chamber ids, acronyms still to resolve,
 * amounts in cents, CNPJ/CPF digits only.
 *
 * @param stateCode           State (UF) acronym, or null.
 * @param partyAcronym Party acronym on the date, resolved to an id on persistence; may be null.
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
        String    documentNumber,
        long      documentAmount,
        long      disallowedAmount,
        long      netAmount,
        int       year,
        int       month,
        int       installment,
        String    documentUrl
) {}
