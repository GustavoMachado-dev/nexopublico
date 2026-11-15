package br.dev.gfmachado.nexopublico.core.rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Valores incomuns (outliers) dentro de um grupo de comparação, por três métodos à escolha:
 *
 *   MAD        z robusto (Iglewicz e Hoaglin): incomum se 0,6745 × (x − mediana) ÷ MAD > k.
 *              Com MAD zero o z não existe e vale o percentil 90, como na regra "acima do padrão" do site.
 *   IQR        cerca de Tukey: incomum se x > Q3 + k × (Q3 − Q1).
 *   PERCENTIL  incomum se x passa do percentil p (marca sempre cerca de 100 − p % do grupo).
 *
 * Na escala LOG, MAD e IQR são aplicados ao logaritmo dos valores: valores em reais são muito assimétricos
 * (muitos pequenos, poucos enormes), e no log a cauda longa não infla o limite. O percentil não muda com a escala.
 * O critério padrão (MAD, 3,5, escala VALOR) é exatamente a regra "acima do padrão" ({@link AvaliacaoGasto}).
 *
 * Só valores positivos entram (negativos são estornos). Grupos com menos de {@link #MINIMO_AMOSTRA} valores
 * não são avaliados: os quartis e o MAD de poucos valores não são confiáveis. Só a cauda de cima é avaliada.
 */
public final class DeteccaoOutliers {

    public enum Metodo { MAD, IQR, PERCENTIL }

    public enum Escala { VALOR, LOG }

    public record Criterio(Metodo metodo, double parametro, Escala escala) {
        /** A regra "acima do padrão" do site. */
        public static final Criterio PADRAO = new Criterio(Metodo.MAD, 3.5, Escala.VALOR);
    }

    /** Por que um grupo não teve limite calculado, ou como o limite foi obtido. */
    public enum Observacao {
        /** Menos de {@link #MINIMO_AMOSTRA} valores positivos. */
        AMOSTRA_PEQUENA,
        /** MAD zero: o limite é o percentil 90 (e acima da mediana). */
        MAD_ZERO_USOU_P90
    }

    /**
     * @param limite      Valor a partir do qual (exclusive) um lançamento é incomum; null quando não avaliado.
     * @param acima       Lançamentos acima do limite; {@code valorAcima} é a soma deles.
     * @param observacao  null quando o método se aplicou normalmente.
     */
    public record Resumo(int quantidade, long minimo, long q1, long mediana, long q3, long maximo, long mad,
                         Long limite, int acima, long valorAcima, Observacao observacao) {}

    /** Faixa do histograma em escala logarítmica: [inicio, fim); {@code acima} conta os valores acima do limite. */
    public record Faixa(long inicio, long fim, int total, int acima) {}

    public static final int MINIMO_AMOSTRA = 30;
    static final double CONSTANTE_NORMAL = 0.6745;

    private DeteccaoOutliers() {}

    public static Resumo resumir(long[] valores, Criterio criterio) {
        long[] v = Arrays.stream(valores).filter(x -> x > 0).sorted().toArray();
        if (v.length == 0) return new Resumo(0, 0, 0, 0, 0, 0, 0, null, 0, 0, Observacao.AMOSTRA_PEQUENA);
        long mediana = Estatistica.mediana(v);
        long q1 = Estatistica.percentil(v, 25);
        long q3 = Estatistica.percentil(v, 75);
        long mad = Estatistica.mad(v, mediana);
        long minimo = v[0], maximo = v[v.length - 1];
        if (v.length < MINIMO_AMOSTRA) {
            return new Resumo(v.length, minimo, q1, mediana, q3, maximo, mad, null, 0, 0, Observacao.AMOSTRA_PEQUENA);
        }

        Observacao obs = null;
        long limite;
        switch (criterio.metodo()) {
            case PERCENTIL -> limite = percentil(v, criterio.parametro());
            case IQR -> limite = criterio.escala() == Escala.LOG
                    ? piso(q3 * Math.pow((double) q3 / q1, criterio.parametro()))
                    : piso(q3 + criterio.parametro() * (q3 - q1));
            default -> {
                double madEscala = criterio.escala() == Escala.LOG ? madLog(v) : mad;
                if (madEscala == 0) {
                    obs = Observacao.MAD_ZERO_USOU_P90;
                    limite = Math.max(Estatistica.percentil(v, 90), mediana);
                } else if (criterio.escala() == Escala.LOG) {
                    limite = piso(Math.exp(Math.log(mediana) + criterio.parametro() * madEscala / CONSTANTE_NORMAL));
                } else {
                    limite = piso(mediana + criterio.parametro() * mad / CONSTANTE_NORMAL);
                }
            }
        }
        int acima = 0;
        long soma = 0;
        for (int i = v.length - 1; i >= 0 && v[i] > limite; i--) {
            acima++;
            soma += v[i];
        }
        return new Resumo(v.length, minimo, q1, mediana, q3, maximo, mad, limite, acima, soma, obs);
    }

    /** Histograma com faixas de largura igual na escala logarítmica, do menor ao maior valor positivo. */
    public static List<Faixa> histograma(long[] valores, Long limite, int faixas) {
        long[] v = Arrays.stream(valores).filter(x -> x > 0).sorted().toArray();
        List<Faixa> resultado = new ArrayList<>();
        if (v.length == 0) return resultado;
        double inicio = Math.log(v[0]);
        double largura = (Math.log(v[v.length - 1]) - inicio) / faixas;
        if (largura == 0) {
            resultado.add(new Faixa(v[0], v[0] + 1, v.length, limite != null && v[0] > limite ? v.length : 0));
            return resultado;
        }
        int[] total = new int[faixas];
        int[] acima = new int[faixas];
        for (long x : v) {
            int i = Math.min(faixas - 1, (int) ((Math.log(x) - inicio) / largura));
            total[i]++;
            if (limite != null && x > limite) acima[i]++;
        }
        for (int i = 0; i < faixas; i++) {
            resultado.add(new Faixa(arredondar(Math.exp(inicio + i * largura)), arredondar(Math.exp(inicio + (i + 1) * largura)),
                    total[i], acima[i]));
        }
        return resultado;
    }

    /** Percentil fracionário (ex.: 99,5) pelo posto mais próximo, como {@link Estatistica#percentil}. */
    static long percentil(long[] ordenados, double p) {
        int posto = (int) Math.ceil(p / 100.0 * ordenados.length);
        return ordenados[Math.min(ordenados.length, Math.max(posto, 1)) - 1];
    }

    /** MAD dos logaritmos. */
    private static double madLog(long[] ordenados) {
        double[] logs = Arrays.stream(ordenados).mapToDouble(Math::log).toArray();
        double med = medianaDouble(logs);
        double[] desvios = Arrays.stream(logs).map(x -> Math.abs(x - med)).sorted().toArray();
        return medianaDouble(desvios);
    }

    private static double medianaDouble(double[] ordenados) {
        int n = ordenados.length;
        return n % 2 == 1 ? ordenados[n / 2] : (ordenados[n / 2 - 1] + ordenados[n / 2]) / 2;
    }

    private static long arredondar(double v) {
        return Math.round(v);
    }

    /**
     * Limite inteiro equivalente a um limite real L para valores inteiros: x > L ⇔ x > piso(L). Assim o critério
     * padrão dá exatamente a mesma resposta que {@link AvaliacaoGasto#acimaDoPadrao}.
     */
    private static long piso(double v) {
        return (long) Math.floor(v);
    }
}
