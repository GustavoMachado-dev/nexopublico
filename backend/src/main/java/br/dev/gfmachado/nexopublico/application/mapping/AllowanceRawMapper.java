package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Converts a line of the allowance (CEAP) file into an AllowanceEntry.
 *
 * When changing any rule here, increment VERSION: it is stored in
 * {@code controle.carga} and identifies which data loads need to be reprocessed.
 */
public final class AllowanceRawMapper {

    public static final int VERSION = 1;

    private AllowanceRawMapper() {}

    /**
     * Empty for lines with no deputy
     * (leadership entries, e.g. "LID.GOV-CD").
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

    /**
     * "1148.7" → 114870.
     * Empty → 0.
     */
    static long cents(String value) {
        if (empty(value)) return 0;
        return new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    /**
     * "2024-02-07T00:00:00" → 2024-02-07.
     * Empty → null.
     */
    static LocalDate date(String value) {
        if (empty(value)) return null;
        String v = value.trim();
        return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
    }

    static String digitsOnly(String value) {
        if (value == null) return null;
        String digits = value.replaceAll("\\D", "");
        return digits.isEmpty() ? null : digits;
    }

    /**
     * Leaderships come with "NA";
     * only 2-letter acronyms are states (UF).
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
