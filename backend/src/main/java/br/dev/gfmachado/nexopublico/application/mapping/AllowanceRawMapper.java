package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/* Converts a row from the CEAP allowance file into an AllowanceEntry. */
public final class AllowanceRawMapper {

    /*
     * Stored in controle.carga to identify data loads that require reprocessing.
     * Increment this version whenever a conversion rule changes.
     */
    public static final int VERSION = 1;

    /* Prevents direct instantiation of the mapper. */
    private AllowanceRawMapper() {}

    /*
     * Rows without a deputy ID produce an empty result.
     * This includes leadership entries such as "LID.GOV-CD".
     */
    public static Optional<AllowanceEntry> toEntry(CotaArquivoRaw raw) {
        if (empty(raw.ideCadastro())) return Optional.empty();
        return Optional.of(new AllowanceEntry(
                Integer.parseInt(raw.ideCadastro().trim()),
                raw.txNomeParlamentar().trim(),
                stateCode(raw.sgUF()),
                empty(raw.sgPartido()) ? null : raw.sgPartido().trim(),
                raw.txtDescricao().trim(),
                empty(raw.txtFornecedor()) ? null : raw.txtFornecedor().trim(),
                digitsOnly(raw.txtCNPJCPF()),
                date(raw.datEmissao()),
                empty(raw.txtNumero()) ? null : raw.txtNumero().trim(),
                cents(raw.vlrDocumento()),
                cents(raw.vlrGlosa()),
                cents(raw.vlrLiquido()),
                Integer.parseInt(raw.numAno().trim()),
                Integer.parseInt(raw.numMes().trim()),
                empty(raw.numParcela()) ? 0 : Integer.parseInt(raw.numParcela().trim()),
                empty(raw.urlDocumento()) ? null : raw.urlDocumento().trim()));
    }

    /*
     * Rounds half up to two decimal places and converts the result to cents.
     * For example, "1148.7" becomes 114870. Missing or blank values yield zero.
     */
    static long cents(String value) {
        if (empty(value)) return 0;
        return new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    /*
     * Parses the date portion of values such as "2024-02-07T00:00:00".
     * Missing or blank values yield null.
     */
    static LocalDate date(String value) {
        if (empty(value)) return null;
        String v = value.trim();
        return LocalDate.parse(
            v.length() > 10 ? v.substring(0, 10) : v
        );
    }

    /* Keeps the digits of the supplier's CPF or CNPJ and yields null when none remain. */
    static String digitsOnly(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    /*
     * Uppercases and keeps state codes with two characters.
     * Missing or blank values, other lengths and the NA leadership marker yield null.
     */
    static String stateCode(String value) {
        if (empty(value)) return null;
        String v = value.trim().toUpperCase();
        return v.length() == 2 && !v.equals("NA") ? v : null;
    }

    private static boolean empty(String value) {
        return value == null || value.isBlank();
    }
}