package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Converte uma linha do arquivo da cota em AllowanceEntry.
 * Ao mudar qualquer regra daqui, incremente VERSAO: ela é gravada em controle.carga e identifica quais
 * cargas precisam ser reprocessadas.
 */
public final class AllowanceRawMapper {

    public static final int VERSION = 1;

    private AllowanceRawMapper() {}

    /** Vazio para linhas sem deputado (lançamentos de lideranças, ex.: "LID.GOV-CD"). */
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

    /** "1148.7" → 114870. Vazio → 0. */
    static long cents(String value) {
        if (empty(value)) return 0;
        return new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    /** "2024-02-07T00:00:00" → 2024-02-07. Vazio → null. */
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

    /** Lideranças vêm com "NA"; só siglas de 2 letras são UFs. */
    static String stateCode(String value) {
        if (empty(value)) return null;
        String v = value.trim().toUpperCase();
        return v.length() == 2 && !v.equals("NA") ? v : null;
    }

    private static boolean empty(String value) {
        return value == null || value.isBlank();
    }
}
