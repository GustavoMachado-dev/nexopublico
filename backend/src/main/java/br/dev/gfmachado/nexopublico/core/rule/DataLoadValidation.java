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
 * Abaixo de {@link #MINIMO_PARA_COMPARAR} linhas, a comparação não é confiável e só o arquivo vazio é recusado.
 */
public final class DataLoadValidation {

    static final double QUEDA_MAXIMA = 0.5;
    static final int MINIMO_PARA_COMPARAR = 100;

    /** Números da última carga concluída do mesmo arquivo. */
    public record Previous(int linhasLidas, int linhasGravadas, boolean mesmaVersao, List<String> colunas) {}

    private DataLoadValidation() {}

    /** Recusa se faltar coluna exigida; devolve o aviso de colunas novas em relação à carga anterior, se houver. */
    public static Optional<String> verificarFormato(Collection<String> exigidas, List<String> recebidas,
                                                    Optional<Previous> anterior) {
        Set<String> faltando = new TreeSet<>(exigidas);
        recebidas.forEach(faltando::remove);
        if (!faltando.isEmpty()) {
            throw new DataLoadRejectedException(Reason.FORMATO,
                    "Colunas ausentes no arquivo: " + String.join(", ", faltando) + ". Recebidas: "
                            + String.join(", ", recebidas));
        }
        if (anterior.isEmpty() || anterior.get().colunas() == null) return Optional.empty();
        Set<String> novas = new TreeSet<>(recebidas);
        anterior.get().colunas().forEach(novas::remove);
        Set<String> removidas = new TreeSet<>(anterior.get().colunas());
        recebidas.forEach(removidas::remove);
        if (novas.isEmpty() && removidas.isEmpty()) return Optional.empty();
        StringBuilder aviso = new StringBuilder("Cabeçalho diferente da carga anterior.");
        if (!novas.isEmpty()) aviso.append(" Colunas novas: ").append(String.join(", ", novas)).append('.');
        if (!removidas.isEmpty()) aviso.append(" Colunas que deixaram de vir (não usadas): ").append(String.join(", ", removidas)).append('.');
        return Optional.of(aviso.toString());
    }

    public static void verificarSanidade(int lidas, int gravadas, Optional<Previous> anterior) {
        if (lidas == 0) throw new DataLoadRejectedException(Reason.SANIDADE, "O arquivo não tem linhas de dados.");
        if (anterior.isEmpty() || anterior.get().linhasLidas() < MINIMO_PARA_COMPARAR) {
            if (gravadas == 0 && lidas >= MINIMO_PARA_COMPARAR) {
                throw new DataLoadRejectedException(Reason.SANIDADE,
                        "Nenhuma das " + lidas + " linhas lidas foi gravada.");
            }
            return;
        }
        Previous a = anterior.get();
        if (lidas < a.linhasLidas() * QUEDA_MAXIMA) {
            throw new DataLoadRejectedException(Reason.SANIDADE, String.format(Locale.ROOT,
                    "O arquivo tem %d linhas, menos da metade das %d da carga anterior.", lidas, a.linhasLidas()));
        }
        if (!a.mesmaVersao() || a.linhasGravadas() == 0) return;
        double atual = (double) gravadas / lidas;
        double antes = (double) a.linhasGravadas() / a.linhasLidas();
        if (atual < antes * QUEDA_MAXIMA) {
            throw new DataLoadRejectedException(Reason.SANIDADE, String.format(Locale.ROOT,
                    "Só %.1f%% das linhas foram gravadas (%d de %d); na carga anterior, %.1f%%. Algum valor do "
                            + "arquivo pode ter mudado de formato.", atual * 100, gravadas, lidas, antes * 100));
        }
    }
}
