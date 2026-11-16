package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;

import java.time.LocalDate;
import java.util.List;

/**
 * Visit counts ({@code leitura.visitas_dia}), hashes of the current day ({@code controle.visita_hash}) and visit
 * origins ({@code leitura.origens_dia}).
 */
public interface VisitPort {

    /**
     * Counts a page view for the day and, if the hash has not appeared yet that day and {@code acceptNewVisit},
     * a visit.
     *
     * @return true if it counted a visit.
     */
    boolean register(LocalDate day, byte[] hash, boolean acceptNewVisit);

    Visits counts(LocalDate today);

    /**
     * Adds one visit to the origin for the day. If the day already has {@code originsCap} distinct origins of that
     * kind and this is not one of them, it is added to '*' (others).
     */
    void recordOrigin(LocalDate day, String kind, String origin, int originsCap);

    /** Visits per kind and origin in the period; origins below {@code min} are summed into '*'. */
    List<OriginsAndAccesses.Origin> origins(LocalDate start, LocalDate end, int min);

    /** Deletes hashes from previous days: without that day's salt, they are useless. */
    void deleteHashesBefore(LocalDate day);
}
