package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Contagem de visitas por período de calendário (horário de Brasília).
 *
 * Visit: um navegador distinto num dia. Num período maior que um dia, {@code visitas} é a soma das visitas
 * diárias: a mesma pessoa em dois dias conta duas vezes (o método não reconhece navegadores entre dias).
 *
 * @param desde Primeiro dia com contagem; null se ainda não houve visita.
 */
public record Visits(DatePeriod hoje, DatePeriod semana, DatePeriod mes, DatePeriod ano, DatePeriod total, LocalDate desde) {

    /** @param inicio Primeiro dia do período (a semana começa na segunda-feira). */
    public record DatePeriod(LocalDate inicio, long visitas, long paginas) {}
}
