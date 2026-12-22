package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/** Converts a row from the CEAP allowance file into an AllowanceEntry. */
public final class AllowanceRawMapper {

    /**
     * Stored in controle.carga to identify data loads that require reprocessing.
     * Increment this version whenever a conversion rule changes.
     */
    public static final int VERSION = 2;

    /**
     * Subquota of the housing allowance complement (Complementação do auxílio-moradia), which the Chamber published
     * with a negative net amount up to 2024.
     */
    static final String HOUSING_COMPLEMENT = "40";

    /** Prevents direct instantiation of the mapper. */
    private AllowanceRawMapper() {}

    /**
     * Rows without a deputy ID produce an empty result.
     * This includes leadership entries such as "LID.GOV-CD".
     */
    public static Optional<AllowanceEntry> toEntry(CotaArquivoRaw raw) {
        if (empty(raw.ideCadastro())) {
            return Optional.empty();
        }

        return Optional.of(
            new AllowanceEntry(
                parseRequiredInt(raw.ideCadastro()),
                raw.txNomeParlamentar().trim(),
                stateCode(raw.sgUF()),
                trimToNull(raw.sgPartido()),
                raw.txtDescricao().trim(),
                trimToNull(raw.txtFornecedor()),
                digitsOnly(raw.txtCNPJCPF()),
                date(raw.datEmissao()),
                trimToNull(raw.txtNumero()),
                cents(raw.vlrDocumento()),
                cents(raw.vlrGlosa()),
                netAmount(raw),
                parseRequiredInt(raw.numAno()),
                parseRequiredInt(raw.numMes()),
                empty(raw.numParcela()) ? 0 : parseRequiredInt(raw.numParcela()),
                trimToNull(raw.urlDocumento())
            )
        );
    }

    /**
     * Net amount in cents. From 2026 on, the Chamber publishes most entries with the net amount negated (document of
     * 176.01, no disallowance, net amount of -176.01), in the file as in the API, so a positive document with a
     * negative net amount takes its absolute value. Two cases keep the sign: reversals, whose document amount is
     * negative too, and the housing allowance complement, published as negative before 2026.
     */
    static long netAmount(CotaArquivoRaw raw) {
        long net = cents(raw.vlrLiquido());
        boolean negated = net < 0
            && cents(raw.vlrDocumento()) > 0
            && !HOUSING_COMPLEMENT.equals(trimToNull(raw.numSubCota()));

        return negated ? -net : net;
    }

    /**
     * Rounds half up to two decimal places and converts the result to cents.
     * For example, "1148.7" becomes 114870. Missing or blank values yield zero.
     */
    static long cents(String value) {
        if (empty(value)) {
            return 0;
        }

        return new BigDecimal(value.trim())
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact();
    }

    /**
     * Parses the date portion of values such as "2024-02-07T00:00:00".
     * Missing or blank values yield null.
     */
    static LocalDate date(String value) {
        if (empty(value)) {
            return null;
        }

        String v = value.trim();
        return LocalDate.parse(
            v.length() > 10 ? v.substring(0, 10) : v
        );
    }

    /** Keeps the digits of the supplier's CPF or CNPJ and yields null when none remain. */
    static String digitsOnly(String value) {
        if (value == null) {
            return null;
        }

        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    /**
     * Uppercases and keeps state codes with two characters.
     * Missing or blank values, other lengths and the NA leadership marker yield null.
     */
    static String stateCode(String value) {
        if (empty(value)) {
            return null;
        }

        String v = value.trim().toUpperCase();
        return v.length() == 2 && !v.equals("NA") ? v : null;
    }

    /** Returns null for a missing or blank optional field and trims other values. */
    private static String trimToNull(String value) {
        return empty(value) ? null : value.trim();
    }

    /** Trims and parses an integer field that requires a value. */
    private static int parseRequiredInt(String value) {
        return Integer.parseInt(value.trim());
    }

    /** Treats missing and whitespace-only fields as empty. */
    private static boolean empty(String value) {
        return value == null || value.isBlank();
    }
}
