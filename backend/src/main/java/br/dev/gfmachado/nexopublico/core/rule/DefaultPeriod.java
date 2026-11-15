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

    /** Janela das listagens de votações sem período; com busca por texto ou proposição, {@link #SEARCH_DAYS}. */
    public static final int VOTING_DAYS = 90;
    /** Uma busca sem período cobre o maior intervalo aceito (1 ano). */
    public static final int SEARCH_DAYS = 364;
    public static final int AGENDA_DAYS = 7;

    private DefaultPeriod() {}

    /** Ano padrão: o mais recente com dados, sem passar do ano corrente; sem dados, o ano corrente. */
    public static int year(Integer latest, LocalDate today) {
        return latest == null ? today.getYear() : Math.min(latest, today.getYear());
    }

    /** Fim padrão de um período: a data mais recente com dados, sem passar de hoje. */
    public static LocalDate end(LocalDate latest, LocalDate today) {
        return latest == null || latest.isAfter(today) ? today : latest;
    }

    /**
     * Início padrão da agenda: hoje, se há eventos de hoje em diante; senão, a segunda-feira da semana do último
     * evento da base.
     */
    public static LocalDate agendaStart(LocalDate lastEvent, LocalDate today) {
        if (lastEvent == null || !lastEvent.isBefore(today)) return today;
        return lastEvent.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
