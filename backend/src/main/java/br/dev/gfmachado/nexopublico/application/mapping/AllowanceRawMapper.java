package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.CotaArquivoRaw;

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

    public static final int VERSAO = 1;

    private AllowanceRawMapper() {}

    /** Vazio para linhas sem deputado (lançamentos de lideranças, ex.: "LID.GOV-CD"). */
    public static Optional<AllowanceEntry> toLancamento(CotaArquivoRaw raw) {
        if (vazio(raw.ideCadastro())) return Optional.empty();
        return Optional.of(new AllowanceEntry(
                Integer.parseInt(raw.ideCadastro().trim()),
                raw.txNomeParlamentar().trim(),
                uf(raw.sgUF()),
                vazio(raw.sgPartido()) ? null : raw.sgPartido().trim(),
                raw.txtDescricao().trim(),
                vazio(raw.txtFornecedor()) ? null : raw.txtFornecedor().trim(),
                apenasDigitos(raw.txtCNPJCPF()),
                data(raw.datEmissao()),
                vazio(raw.txtNumero()) ? null : raw.txtNumero().trim(),
                centavos(raw.vlrDocumento()),
                centavos(raw.vlrGlosa()),
                centavos(raw.vlrLiquido()),
                Integer.parseInt(raw.numAno().trim()),
                Integer.parseInt(raw.numMes().trim()),
                vazio(raw.numParcela()) ? 0 : Integer.parseInt(raw.numParcela().trim()),
                vazio(raw.urlDocumento()) ? null : raw.urlDocumento().trim()));
    }

    /** "1148.7" → 114870. Vazio → 0. */
    static long centavos(String valor) {
        if (vazio(valor)) return 0;
        return new BigDecimal(valor.trim()).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }

    /** "2024-02-07T00:00:00" → 2024-02-07. Vazio → null. */
    static LocalDate data(String valor) {
        if (vazio(valor)) return null;
        String v = valor.trim();
        return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
    }

    static String apenasDigitos(String valor) {
        if (valor == null) return null;
        String digitos = valor.replaceAll("\\D", "");
        return digitos.isEmpty() ? null : digitos;
    }

    /** Lideranças vêm com "NA"; só siglas de 2 letras são UFs. */
    static String uf(String valor) {
        if (vazio(valor)) return null;
        String v = valor.trim().toUpperCase();
        return v.length() == 2 && !v.equals("NA") ? v : null;
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
