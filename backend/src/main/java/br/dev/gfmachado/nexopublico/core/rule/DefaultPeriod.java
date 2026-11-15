package br.dev.gfmachado.nexopublico.core.rule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * Períodos usados quando a consulta não informa um. A referência é o dado mais recente da base, nunca uma data
 * sem dados: se a última carga terminou antes de hoje (Câmara em recesso, carga atrasada, base local antiga),
 * a página mostra o último período com dados em vez de uma lista vazia.
 */
public final class DefaultPeriod {

    /** Janela das listagens de votações sem período; com busca por texto ou proposição, {@link #DIAS_BUSCA}. */
    public static final int DIAS_VOTACOES = 90;
    /** Uma busca sem período cobre o maior intervalo aceito (1 ano). */
    public static final int DIAS_BUSCA = 364;
    public static final int DIAS_AGENDA = 7;

    private DefaultPeriod() {}

    /** Ano padrão: o mais recente com dados, sem passar do ano corrente; sem dados, o ano corrente. */
    public static int ano(Integer maisRecente, LocalDate hoje) {
        return maisRecente == null ? hoje.getYear() : Math.min(maisRecente, hoje.getYear());
    }

    /** Fim padrão de um período: a data mais recente com dados, sem passar de hoje. */
    public static LocalDate fim(LocalDate maisRecente, LocalDate hoje) {
        return maisRecente == null || maisRecente.isAfter(hoje) ? hoje : maisRecente;
    }

    /**
     * Início padrão da agenda: hoje, se há eventos de hoje em diante; senão, a segunda-feira da semana do último
     * evento da base.
     */
    public static LocalDate inicioAgenda(LocalDate ultimoEvento, LocalDate hoje) {
        if (ultimoEvento == null || !ultimoEvento.isBefore(hoje)) return hoje;
        return ultimoEvento.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
