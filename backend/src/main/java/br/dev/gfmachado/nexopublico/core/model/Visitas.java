package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Contagem de visitas por período de calendário (horário de Brasília).
 *
 * Visita: um navegador distinto num dia. Num período maior que um dia, {@code visitas} é a soma das visitas
 * diárias: a mesma pessoa em dois dias conta duas vezes (o método não reconhece navegadores entre dias).
 *
 * @param desde Primeiro dia com contagem; null se ainda não houve visita.
 */
public record Visitas(Periodo hoje, Periodo semana, Periodo mes, Periodo ano, Periodo total, LocalDate desde) {

    /** @param inicio Primeiro dia do período (a semana começa na segunda-feira). */
    public record Periodo(LocalDate inicio, long visitas, long paginas) {}
}
