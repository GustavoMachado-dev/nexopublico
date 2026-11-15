package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException.Reason;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Validação de um arquivo da Câmara antes de a carga valer.
 *
 * Formato: todas as colunas que os scripts de carga usam precisam estar no cabeçalho. Colunas a mais não
 * impedem a carga, mas viram aviso (a Câmara pode estar mudando o arquivo).
 *
 * Sanidade, comparando com a última carga concluída do mesmo arquivo e da mesma versão de scripts:
 *   - arquivo sem linhas;
 *   - menos da metade das linhas da carga anterior (arquivo truncado ou trocado);
 *   - aproveitamento (gravadas ÷ lidas) abaixo da metade do anterior: valores num formato que a conversão
 *     não reconhece são descartados em silêncio pelos filtros dos scripts, e a carga apagaria dados bons.
 * Abaixo de {@link #MIN_TO_COMPARE} linhas, a comparação não é confiável e só o arquivo vazio é recusado.
 */
public final class DataLoadValidation {

    static final double MAX_DROP = 0.5;
    static final int MIN_TO_COMPARE = 100;

    /** Números da última carga concluída do mesmo arquivo. */
    public record Previous(int linhasLidas, int linhasGravadas, boolean sameVersion, List<String> colunas) {}

    private DataLoadValidation() {}

    /** Recusa se faltar coluna exigida; devolve o aviso de colunas novas em relação à carga anterior, se houver. */
    public static Optional<String> verifyFormat(Collection<String> required, List<String> received,
                                                    Optional<Previous> previous) {
        Set<String> missing = new TreeSet<>(required);
        received.forEach(missing::remove);
        if (!missing.isEmpty()) {
            throw new DataLoadRejectedException(Reason.FORMATO,
                    "Colunas ausentes no arquivo: " + String.join(", ", missing) + ". Recebidas: "
                            + String.join(", ", received));
        }
        if (previous.isEmpty() || previous.get().colunas() == null) return Optional.empty();
        Set<String> newItems = new TreeSet<>(received);
        previous.get().colunas().forEach(newItems::remove);
        Set<String> removed = new TreeSet<>(previous.get().colunas());
        received.forEach(removed::remove);
        if (newItems.isEmpty() && removed.isEmpty()) return Optional.empty();
        StringBuilder aviso = new StringBuilder("Cabeçalho diferente da carga anterior.");
        if (!newItems.isEmpty()) aviso.append(" Colunas novas: ").append(String.join(", ", newItems)).append('.');
        if (!removed.isEmpty()) aviso.append(" Colunas que deixaram de vir (não usadas): ").append(String.join(", ", removed)).append('.');
        return Optional.of(aviso.toString());
    }

    public static void checkSanity(int readRows, int writtenRows, Optional<Previous> previous) {
        if (readRows == 0) throw new DataLoadRejectedException(Reason.SANIDADE, "O arquivo não tem linhas de dados.");
        if (previous.isEmpty() || previous.get().linhasLidas() < MIN_TO_COMPARE) {
            if (writtenRows == 0 && readRows >= MIN_TO_COMPARE) {
                throw new DataLoadRejectedException(Reason.SANIDADE,
                        "Nenhuma das " + readRows + " linhas lidas foi gravada.");
            }
            return;
        }
        Previous a = previous.get();
        if (readRows < a.linhasLidas() * MAX_DROP) {
            throw new DataLoadRejectedException(Reason.SANIDADE, String.format(Locale.ROOT,
                    "O arquivo tem %d linhas, menos da metade das %d da carga anterior.", readRows, a.linhasLidas()));
        }
        if (!a.sameVersion() || a.linhasGravadas() == 0) return;
        double atual = (double) writtenRows / readRows;
        double before = (double) a.linhasGravadas() / a.linhasLidas();
        if (atual < before * MAX_DROP) {
            throw new DataLoadRejectedException(Reason.SANIDADE, String.format(Locale.ROOT,
                    "Só %.1f%% das linhas foram gravadas (%d de %d); na carga anterior, %.1f%%. Algum valor do "
                            + "arquivo pode ter mudado de formato.", atual * 100, writtenRows, readRows, before * 100));
        }
    }
}
