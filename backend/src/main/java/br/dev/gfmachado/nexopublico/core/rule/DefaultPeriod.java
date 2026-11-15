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
    public static int ano(Integer latest, LocalDate hoje) {
        return latest == null ? hoje.getYear() : Math.min(latest, hoje.getYear());
    }

    /** Fim padrão de um período: a data mais recente com dados, sem passar de hoje. */
    public static LocalDate fim(LocalDate latest, LocalDate hoje) {
        return latest == null || latest.isAfter(hoje) ? hoje : latest;
    }

    /**
     * Início padrão da agenda: hoje, se há eventos de hoje em diante; senão, a segunda-feira da semana do último
     * evento da base.
     */
    public static LocalDate agendaStart(LocalDate ultimoEvento, LocalDate hoje) {
        if (ultimoEvento == null || !ultimoEvento.isBefore(hoje)) return hoje;
        return ultimoEvento.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
